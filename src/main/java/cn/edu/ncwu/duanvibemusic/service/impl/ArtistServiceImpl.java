package cn.edu.ncwu.duanvibemusic.service.impl;

import cn.edu.ncwu.duanvibemusic.constant.MessageConstant;
import cn.edu.ncwu.duanvibemusic.mapper.ArtistMapper;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistUpdateDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Artist;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import cn.edu.ncwu.duanvibemusic.service.IArtistService;
import cn.edu.ncwu.duanvibemusic.service.MinioService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@Service
public class ArtistServiceImpl extends ServiceImpl<ArtistMapper, Artist> implements IArtistService {

    @Autowired
    private ArtistMapper artistMapper;

    @Autowired
    private MinioService minioService;

    /**
     * 获取歌手数量
     *
     * @param gender 性别
     * @param area   地区
     * @return 歌手数量
     */
    @Override
    @Cacheable(cacheNames = "artistCache", key = "'count-' + (#gender ?: 'all') + '-' + (#area ?: 'all')")
    public Result<Long> getAllArtistsCount(Integer gender, String area) {
        LambdaQueryWrapper<Artist> queryWrapper = Wrappers.<Artist>lambdaQuery()
                .eq(gender != null, Artist::getGender, gender)
                .eq(StringUtils.hasText(area), Artist::getArea, area);

        return Result.success(artistMapper.selectCount(queryWrapper));
    }

    /**
     * 分页查询歌手信息
     *
     * @param artistDTO 歌手查询条件
     * @return 歌手分页信息
     */
    @Override
    @Cacheable(cacheNames = "artistCache",
            key = "#artistDTO.pageNum + '-' + #artistDTO.pageSize + '-' + #artistDTO.artistName + '-' + #artistDTO.gender + '-' + #artistDTO.area")
    public Result<PageResult<Artist>> getAllArtistsAndDetail(ArtistDTO artistDTO) {
        Page<Artist> page = new Page<>(artistDTO.getPageNum(), artistDTO.getPageSize());

        LambdaQueryWrapper<Artist> queryWrapper = Wrappers.<Artist>lambdaQuery()
                .like(StringUtils.hasText(artistDTO.getArtistName()), Artist::getArtistName, artistDTO.getArtistName())
                .eq(artistDTO.getGender() != null, Artist::getGender, artistDTO.getGender())
                .eq(StringUtils.hasText(artistDTO.getArea()), Artist::getArea, artistDTO.getArea())
                .orderByDesc(Artist::getArtistId);

        IPage<Artist> artistPage = artistMapper.selectPage(page, queryWrapper);

        return Result.success(new PageResult<>(artistPage.getTotal(), artistPage.getRecords()));
    }

    /**
     * 新增歌手
     *
     * @param artistAddDTO 歌手信息
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "artistCache", allEntries = true)
    public Result addArtist(ArtistAddDTO artistAddDTO) {
        Artist artist = new Artist();
        BeanUtils.copyProperties(artistAddDTO, artist);

        if (artistMapper.insert(artist) == 0) {
            return Result.error(MessageConstant.ADD + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.ADD + MessageConstant.SUCCESS);
    }

    /**
     * 更新歌手信息
     *
     * @param artistUpdateDTO 歌手信息
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "artistCache", allEntries = true)
    public Result updateArtist(ArtistUpdateDTO artistUpdateDTO) {
        Artist artist = new Artist();
        BeanUtils.copyProperties(artistUpdateDTO, artist);

        if (artistMapper.updateById(artist) == 0) {
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 更新歌手头像：先删除旧头像，再上传新头像，最后更新数据库
     *
     * @param artistId 歌手id
     * @param avatar   新头像文件
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "artistCache", allEntries = true)
    public Result updateArtistAvatar(Long artistId, MultipartFile avatar) {
        Artist artist = artistMapper.selectById(artistId);
        if (artist == null) {
            return Result.error(MessageConstant.ARTIST + MessageConstant.NOT_EXIST);
        }

        // 1. 先删除旧头像文件
        deleteAvatarQuietly(artist.getAvatar());

        // 2. 再上传新头像
        String avatarUrl;
        try {
            avatarUrl = minioService.uploadFile(avatar, "artists");
        } catch (Exception e) {
            log.error("上传歌手头像失败，artistId={}", artistId, e);
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        // 3. 更新数据库；失败则清理刚上传的新文件，避免留下孤儿文件
        if (artistMapper.updateById(new Artist().setArtistId(artistId).setAvatar(avatarUrl)) == 0) {
            deleteAvatarQuietly(avatarUrl);
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 删除歌手
     *
     * @param artistId 歌手id
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "artistCache", allEntries = true)
    public Result deleteArtist(Long artistId) {
        // 先查出头像地址，删除数据库记录后同步删除 MinIO 中的文件
        Artist artist = artistMapper.selectById(artistId);
        if (artist == null) {
            return Result.error(MessageConstant.ARTIST + MessageConstant.NOT_EXIST);
        }

        if (artistMapper.deleteById(artistId) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        deleteAvatarQuietly(artist.getAvatar());
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 批量删除歌手
     *
     * @param artistIds 歌手id列表
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "artistCache", allEntries = true)
    public Result deleteArtists(List<Long> artistIds) {
        if (artistIds == null || artistIds.isEmpty()) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        // 先查出所有头像地址，删除数据库记录后同步删除 MinIO 中的文件
        List<Artist> artists = artistMapper.selectByIds(artistIds);
        if (artistMapper.deleteByIds(artistIds) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        artists.stream()
                .map(Artist::getAvatar)
                .filter(StringUtils::hasText)
                .forEach(this::deleteAvatarQuietly);
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 删除歌手头像文件。
     * 数据库记录已删除，文件删除失败只记录日志，不影响接口返回。
     *
     * @param avatarUrl 头像地址
     */
    private void deleteAvatarQuietly(String avatarUrl) {
        if (!StringUtils.hasText(avatarUrl)) {
            return;
        }
        try {
            minioService.deleteFile(avatarUrl);
        } catch (Exception e) {
            log.warn("删除歌手头像失败，avatar={}", avatarUrl, e);
        }
    }

}

package cn.edu.ncwu.duanvibemusic.service.impl;

import cn.edu.ncwu.duanvibemusic.constant.MessageConstant;
import cn.edu.ncwu.duanvibemusic.mapper.ArtistMapper;
import cn.edu.ncwu.duanvibemusic.mapper.SongMapper;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistNameVO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistUpdateDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Artist;
import cn.edu.ncwu.duanvibemusic.model.entity.Song;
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
import java.util.stream.Collectors;

@Slf4j
@Service
public class ArtistServiceImpl extends ServiceImpl<ArtistMapper, Artist> implements IArtistService {

    @Autowired
    private ArtistMapper artistMapper;

    @Autowired
    private SongMapper songMapper;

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
     * 获取所有歌手 id 和姓名
     *
     * @return 歌手名称列表
     */
    @Override
    @Cacheable(cacheNames = "artistCache", key = "'allArtistNames'")
    public Result<List<ArtistNameVO>> getAllArtistNames() {
        List<Artist> artists = artistMapper.selectList(Wrappers.<Artist>lambdaQuery()
                .select(Artist::getArtistId, Artist::getArtistName)
                .orderByDesc(Artist::getArtistId));

        List<ArtistNameVO> artistNameVOList = artists.stream()
                .map(artist -> {
                    ArtistNameVO artistNameVO = new ArtistNameVO();
                    BeanUtils.copyProperties(artist, artistNameVO);
                    return artistNameVO;
                })
                .collect(Collectors.toList());

        return Result.success(artistNameVOList);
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
    @CacheEvict(cacheNames = {"artistCache", "songCache"}, allEntries = true)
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
        deleteFileQuietly(artist.getAvatar());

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
            deleteFileQuietly(avatarUrl);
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
    @CacheEvict(cacheNames = {"artistCache", "songCache"}, allEntries = true)
    public Result deleteArtist(Long artistId) {
        // 先查出头像以及该歌手歌曲的封面/音频地址
        Artist artist = artistMapper.selectById(artistId);
        if (artist == null) {
            return Result.error(MessageConstant.ARTIST + MessageConstant.NOT_EXIST);
        }
        List<Song> songs = songMapper.selectList(Wrappers.<Song>lambdaQuery()
                .eq(Song::getArtistId, artistId));

        // 外键会级联删除歌曲记录，删除歌手后同步清理 MinIO 文件
        if (artistMapper.deleteById(artistId) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        deleteFileQuietly(artist.getAvatar());
        deleteSongFilesQuietly(songs);
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 批量删除歌手
     *
     * @param artistIds 歌手id列表
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = {"artistCache", "songCache"}, allEntries = true)
    public Result deleteArtists(List<Long> artistIds) {
        if (artistIds == null || artistIds.isEmpty()) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        // 先查出所有头像以及这些歌手歌曲的封面/音频地址
        List<Artist> artists = artistMapper.selectByIds(artistIds);
        List<Song> songs = songMapper.selectList(Wrappers.<Song>lambdaQuery()
                .in(Song::getArtistId, artistIds));

        // 外键会级联删除歌曲记录，删除歌手后同步清理 MinIO 文件
        if (artistMapper.deleteByIds(artistIds) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        artists.stream()
                .map(Artist::getAvatar)
                .filter(StringUtils::hasText)
                .forEach(this::deleteFileQuietly);
        deleteSongFilesQuietly(songs);
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 删除歌手被级联删除的歌曲文件（封面、音频）。
     *
     * @param songs 歌曲列表
     */
    private void deleteSongFilesQuietly(List<Song> songs) {
        for (Song song : songs) {
            deleteFileQuietly(song.getCoverUrl());
            deleteFileQuietly(song.getAudioUrl());
        }
    }

    /**
     * 删除 MinIO 文件，失败只记录日志，不影响接口返回
     *
     * @param fileUrl 文件地址
     */
    private void deleteFileQuietly(String fileUrl) {
        if (!StringUtils.hasText(fileUrl)) {
            return;
        }
        try {
            minioService.deleteFile(fileUrl);
        } catch (Exception e) {
            log.warn("删除文件失败，file={}", fileUrl, e);
        }
    }

}

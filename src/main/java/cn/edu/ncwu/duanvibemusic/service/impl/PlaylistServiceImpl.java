package cn.edu.ncwu.duanvibemusic.service.impl;

import cn.edu.ncwu.duanvibemusic.constant.MessageConstant;
import cn.edu.ncwu.duanvibemusic.mapper.PlaylistMapper;
import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistQueryDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistUpdateDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Playlist;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import cn.edu.ncwu.duanvibemusic.service.IPlaylistService;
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
public class PlaylistServiceImpl extends ServiceImpl<PlaylistMapper, Playlist> implements IPlaylistService {

    @Autowired
    private PlaylistMapper playlistMapper;

    @Autowired
    private MinioService minioService;

    /**
     * 获取歌单数量
     *
     * @param style 歌单风格（可选）
     * @return 歌单数量
     */
    @Override
    @Cacheable(cacheNames = "playlistCache", key = "'count-' + (#style ?: 'all')")
    public Result<Long> getAllPlaylistsCount(String style) {
        LambdaQueryWrapper<Playlist> queryWrapper = Wrappers.<Playlist>lambdaQuery()
                .eq(StringUtils.hasText(style), Playlist::getStyle, style);

        return Result.success(playlistMapper.selectCount(queryWrapper));
    }

    /**
     * 分页查询歌单信息
     *
     * @param playlistQueryDTO 歌单查询条件
     * @return 歌单分页信息
     */
    @Override
    @Cacheable(cacheNames = "playlistCache",
            key = "#playlistQueryDTO.pageNum + '-' + #playlistQueryDTO.pageSize + '-' + #playlistQueryDTO.title + '-' + #playlistQueryDTO.style")
    public Result<PageResult<PlaylistAdminVO>> getAllPlaylists(PlaylistQueryDTO playlistQueryDTO) {
        Page<Playlist> page = new Page<>(playlistQueryDTO.getPageNum(), playlistQueryDTO.getPageSize());

        LambdaQueryWrapper<Playlist> queryWrapper = Wrappers.<Playlist>lambdaQuery()
                .like(StringUtils.hasText(playlistQueryDTO.getTitle()), Playlist::getTitle, playlistQueryDTO.getTitle())
                .eq(StringUtils.hasText(playlistQueryDTO.getStyle()), Playlist::getStyle, playlistQueryDTO.getStyle())
                .orderByDesc(Playlist::getPlaylistId);

        IPage<Playlist> playlistPage = playlistMapper.selectPage(page, queryWrapper);

        List<PlaylistAdminVO> playlistAdminVOList = playlistPage.getRecords().stream()
                .map(playlist -> {
                    PlaylistAdminVO playlistAdminVO = new PlaylistAdminVO();
                    BeanUtils.copyProperties(playlist, playlistAdminVO);
                    return playlistAdminVO;
                })
                .collect(Collectors.toList());

        return Result.success(new PageResult<>(playlistPage.getTotal(), playlistAdminVOList));
    }

    /**
     * 新增歌单
     *
     * @param playlistAddDTO 歌单信息
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "playlistCache", allEntries = true)
    public Result addPlaylist(PlaylistAddDTO playlistAddDTO) {
        Playlist playlist = new Playlist();
        BeanUtils.copyProperties(playlistAddDTO, playlist);

        if (playlistMapper.insert(playlist) == 0) {
            return Result.error(MessageConstant.ADD + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.ADD + MessageConstant.SUCCESS);
    }

    /**
     * 更新歌单信息
     *
     * @param playlistUpdateDTO 歌单信息
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "playlistCache", allEntries = true)
    public Result updatePlaylist(PlaylistUpdateDTO playlistUpdateDTO) {
        Playlist playlistInDB = playlistMapper.selectById(playlistUpdateDTO.getPlaylistId());
        if (playlistInDB == null) {
            return Result.error(MessageConstant.PLAYLIST + MessageConstant.NOT_EXIST);
        }

        Playlist playlist = new Playlist();
        BeanUtils.copyProperties(playlistUpdateDTO, playlist);

        if (playlistMapper.updateById(playlist) == 0) {
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 更新歌单封面：先删除旧封面，再上传新封面，最后更新数据库
     *
     * @param playlistId 歌单id
     * @param cover      新封面文件
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "playlistCache", allEntries = true)
    public Result updatePlaylistCover(Long playlistId, MultipartFile cover) {
        Playlist playlist = playlistMapper.selectById(playlistId);
        if (playlist == null) {
            return Result.error(MessageConstant.PLAYLIST + MessageConstant.NOT_EXIST);
        }

        // 1. 先删除旧封面文件
        deleteFileQuietly(playlist.getCoverUrl());

        // 2. 再上传新封面
        String coverUrl;
        try {
            coverUrl = minioService.uploadFile(cover, "playlists");
        } catch (Exception e) {
            log.error("上传歌单封面失败，playlistId={}", playlistId, e);
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        // 3. 更新数据库；失败则清理刚上传的新文件
        if (playlistMapper.updateById(new Playlist().setPlaylistId(playlistId).setCoverUrl(coverUrl)) == 0) {
            deleteFileQuietly(coverUrl);
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 删除歌单
     *
     * @param playlistId 歌单id
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "playlistCache", allEntries = true)
    public Result deletePlaylist(Long playlistId) {
        Playlist playlist = playlistMapper.selectById(playlistId);
        if (playlist == null) {
            return Result.error(MessageConstant.PLAYLIST + MessageConstant.NOT_EXIST);
        }

        if (playlistMapper.deleteById(playlistId) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        deleteFileQuietly(playlist.getCoverUrl());
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 批量删除歌单
     *
     * @param playlistIds 歌单id列表
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "playlistCache", allEntries = true)
    public Result deletePlaylists(List<Long> playlistIds) {
        if (playlistIds == null || playlistIds.isEmpty()) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        // 先查出封面地址，删除数据库记录后再清理 MinIO 文件
        List<Playlist> playlists = playlistMapper.selectByIds(playlistIds);
        if (playlistMapper.deleteByIds(playlistIds) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        playlists.forEach(playlist -> deleteFileQuietly(playlist.getCoverUrl()));
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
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
            log.warn("删除歌单文件失败，file={}", fileUrl, e);
        }
    }

}

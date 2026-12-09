package cn.edu.ncwu.duanvibemusic.service.impl;

import cn.edu.ncwu.duanvibemusic.constant.MessageConstant;
import cn.edu.ncwu.duanvibemusic.mapper.SongMapper;
import cn.edu.ncwu.duanvibemusic.model.dto.SongAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.SongAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.SongAndArtistDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.SongUpdateDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Song;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import cn.edu.ncwu.duanvibemusic.service.ISongService;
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
public class SongServiceImpl extends ServiceImpl<SongMapper, Song> implements ISongService {

    @Autowired
    private SongMapper songMapper;

    @Autowired
    private MinioService minioService;

    /**
     * 获取歌曲数量
     *
     * @param style 歌曲风格（可选，单个风格）
     * @return 歌曲数量
     */
    @Override
    @Cacheable(cacheNames = "songCache", key = "'count-' + (#style ?: 'all')")
    public Result<Long> getAllSongsCount(String style) {
        // 歌曲风格以逗号分隔存储，按单个风格 token 精确匹配，避免子串误匹配
        LambdaQueryWrapper<Song> queryWrapper = Wrappers.<Song>lambdaQuery()
                .apply(StringUtils.hasText(style), "FIND_IN_SET({0}, style) > 0", style);

        return Result.success(songMapper.selectCount(queryWrapper));
    }

    /**
     * 分页查询歌曲信息
     *
     * @param songAndArtistDTO 歌曲查询条件
     * @return 歌曲分页信息
     */
    @Override
    @Cacheable(cacheNames = "songCache",
            key = "#songAndArtistDTO.pageNum + '-' + #songAndArtistDTO.pageSize + '-' + #songAndArtistDTO.artistId + '-' + #songAndArtistDTO.songName + '-' + #songAndArtistDTO.album")
    public Result<PageResult<SongAdminVO>> getAllSongsByArtist(SongAndArtistDTO songAndArtistDTO) {
        Page<SongAdminVO> page = new Page<>(songAndArtistDTO.getPageNum(), songAndArtistDTO.getPageSize());

        IPage<SongAdminVO> songPage = songMapper.getSongsWithArtistName(page,
                songAndArtistDTO.getArtistId(),
                songAndArtistDTO.getSongName(),
                songAndArtistDTO.getAlbum());

        return Result.success(new PageResult<>(songPage.getTotal(), songPage.getRecords()));
    }

    /**
     * 新增歌曲
     *
     * @param songAddDTO 歌曲信息
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "songCache", allEntries = true)
    public Result addSong(SongAddDTO songAddDTO) {
        Song song = new Song();
        BeanUtils.copyProperties(songAddDTO, song);

        if (songMapper.insert(song) == 0) {
            return Result.error(MessageConstant.ADD + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.ADD + MessageConstant.SUCCESS);
    }

    /**
     * 更新歌曲信息
     *
     * @param songUpdateDTO 歌曲信息
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "songCache", allEntries = true)
    public Result updateSong(SongUpdateDTO songUpdateDTO) {
        Song songInDB = songMapper.selectById(songUpdateDTO.getSongId());
        if (songInDB == null) {
            return Result.error(MessageConstant.SONG + MessageConstant.NOT_EXIST);
        }

        Song song = new Song();
        BeanUtils.copyProperties(songUpdateDTO, song);

        if (songMapper.updateById(song) == 0) {
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 更新歌曲封面：先删除旧封面，再上传新封面，最后更新数据库
     *
     * @param songId 歌曲id
     * @param cover  新封面文件
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "songCache", allEntries = true)
    public Result updateSongCover(Long songId, MultipartFile cover) {
        Song song = songMapper.selectById(songId);
        if (song == null) {
            return Result.error(MessageConstant.SONG + MessageConstant.NOT_EXIST);
        }

        // 1. 先删除旧封面文件
        deleteFileQuietly(song.getCoverUrl());

        // 2. 再上传新封面
        String coverUrl;
        try {
            coverUrl = minioService.uploadFile(cover, "songCovers");
        } catch (Exception e) {
            log.error("上传歌曲封面失败，songId={}", songId, e);
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        // 3. 更新数据库；失败则清理刚上传的新文件
        if (songMapper.updateById(new Song().setSongId(songId).setCoverUrl(coverUrl)) == 0) {
            deleteFileQuietly(coverUrl);
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 更新歌曲音频：先删除旧音频，再上传新音频，最后更新数据库
     *
     * @param songId   歌曲id
     * @param audio    新音频文件
     * @param duration 音频时长
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "songCache", allEntries = true)
    public Result updateSongAudio(Long songId, MultipartFile audio, String duration) {
        if (!StringUtils.hasText(duration)) {
            return Result.error(MessageConstant.SONG + "时长不能为空");
        }

        Song song = songMapper.selectById(songId);
        if (song == null) {
            return Result.error(MessageConstant.SONG + MessageConstant.NOT_EXIST);
        }

        // 1. 先删除旧音频文件
        deleteFileQuietly(song.getAudioUrl());

        // 2. 再上传新音频
        String audioUrl;
        try {
            audioUrl = minioService.uploadFile(audio, "songs");
        } catch (Exception e) {
            log.error("上传歌曲音频失败，songId={}", songId, e);
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        // 3. 更新数据库；失败则清理刚上传的新文件
        Song update = new Song().setSongId(songId).setAudioUrl(audioUrl).setDuration(duration);
        if (songMapper.updateById(update) == 0) {
            deleteFileQuietly(audioUrl);
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 删除歌曲
     *
     * @param songId 歌曲id
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "songCache", allEntries = true)
    public Result deleteSong(Long songId) {
        Song song = songMapper.selectById(songId);
        if (song == null) {
            return Result.error(MessageConstant.SONG + MessageConstant.NOT_EXIST);
        }

        if (songMapper.deleteById(songId) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        deleteFileQuietly(song.getCoverUrl());
        deleteFileQuietly(song.getAudioUrl());
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 批量删除歌曲
     *
     * @param songIds 歌曲id列表
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "songCache", allEntries = true)
    public Result deleteSongs(List<Long> songIds) {
        if (songIds == null || songIds.isEmpty()) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        // 先查出封面/音频地址，删除数据库记录后再清理 MinIO 文件
        List<Song> songs = songMapper.selectByIds(songIds);
        if (songMapper.deleteByIds(songIds) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        songs.forEach(song -> {
            deleteFileQuietly(song.getCoverUrl());
            deleteFileQuietly(song.getAudioUrl());
        });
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
            log.warn("删除歌曲文件失败，file={}", fileUrl, e);
        }
    }

}

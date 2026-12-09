package cn.edu.ncwu.duanvibemusic.service;

import cn.edu.ncwu.duanvibemusic.model.dto.SongAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.SongAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.SongAndArtistDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.SongUpdateDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Song;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ISongService extends IService<Song> {

    /**
     * 获取歌曲数量
     *
     * @param style 歌曲风格（可选，单个风格）
     * @return 歌曲数量
     */
    Result<Long> getAllSongsCount(String style);

    /**
     * 分页查询歌曲信息
     *
     * @param songAndArtistDTO 歌曲查询条件
     * @return 歌曲分页信息
     */
    Result<PageResult<SongAdminVO>> getAllSongsByArtist(SongAndArtistDTO songAndArtistDTO);

    /**
     * 新增歌曲
     *
     * @param songAddDTO 歌曲信息
     * @return 结果
     */
    Result addSong(SongAddDTO songAddDTO);

    /**
     * 更新歌曲信息
     *
     * @param songUpdateDTO 歌曲信息
     * @return 结果
     */
    Result updateSong(SongUpdateDTO songUpdateDTO);

    /**
     * 更新歌曲封面
     *
     * @param songId 歌曲id
     * @param cover  新封面文件
     * @return 结果
     */
    Result updateSongCover(Long songId, MultipartFile cover);

    /**
     * 更新歌曲音频
     *
     * @param songId   歌曲id
     * @param audio    新音频文件
     * @param duration 音频时长
     * @return 结果
     */
    Result updateSongAudio(Long songId, MultipartFile audio, String duration);

    /**
     * 删除歌曲
     *
     * @param songId 歌曲id
     * @return 结果
     */
    Result deleteSong(Long songId);

    /**
     * 批量删除歌曲
     *
     * @param songIds 歌曲id列表
     * @return 结果
     */
    Result deleteSongs(List<Long> songIds);

}

package cn.edu.ncwu.duanvibemusic.service;

import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistQueryDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.PlaylistUpdateDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Playlist;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IPlaylistService extends IService<Playlist> {

    /**
     * 获取歌单数量
     *
     * @param style 歌单风格（可选）
     * @return 歌单数量
     */
    Result<Long> getAllPlaylistsCount(String style);

    /**
     * 分页查询歌单信息
     *
     * @param playlistQueryDTO 歌单查询条件
     * @return 歌单分页信息
     */
    Result<PageResult<PlaylistAdminVO>> getAllPlaylists(PlaylistQueryDTO playlistQueryDTO);

    /**
     * 新增歌单
     *
     * @param playlistAddDTO 歌单信息
     * @return 结果
     */
    Result addPlaylist(PlaylistAddDTO playlistAddDTO);

    /**
     * 更新歌单信息
     *
     * @param playlistUpdateDTO 歌单信息
     * @return 结果
     */
    Result updatePlaylist(PlaylistUpdateDTO playlistUpdateDTO);

    /**
     * 更新歌单封面
     *
     * @param playlistId 歌单id
     * @param cover      新封面文件
     * @return 结果
     */
    Result updatePlaylistCover(Long playlistId, MultipartFile cover);

    /**
     * 删除歌单
     *
     * @param playlistId 歌单id
     * @return 结果
     */
    Result deletePlaylist(Long playlistId);

    /**
     * 批量删除歌单
     *
     * @param playlistIds 歌单id列表
     * @return 结果
     */
    Result deletePlaylists(List<Long> playlistIds);

}

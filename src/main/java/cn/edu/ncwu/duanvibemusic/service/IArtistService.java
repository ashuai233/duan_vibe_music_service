package cn.edu.ncwu.duanvibemusic.service;

import cn.edu.ncwu.duanvibemusic.model.dto.ArtistAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistNameVO;
import cn.edu.ncwu.duanvibemusic.model.dto.ArtistUpdateDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Artist;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IArtistService extends IService<Artist> {

    /**
     * 获取歌手数量
     *
     * @param gender 性别
     * @param area   地区
     * @return 歌手数量
     */
    Result<Long> getAllArtistsCount(Integer gender, String area);

    /**
     * 分页查询歌手信息
     *
     * @param artistDTO 歌手查询条件
     * @return 歌手分页信息
     */
    Result<PageResult<Artist>> getAllArtistsAndDetail(ArtistDTO artistDTO);

    /**
     * 获取所有歌手 id 和姓名
     *
     * @return 歌手名称列表
     */
    Result<List<ArtistNameVO>> getAllArtistNames();

    /**
     * 新增歌手
     *
     * @param artistAddDTO 歌手信息
     * @return 结果
     */
    Result addArtist(ArtistAddDTO artistAddDTO);

    /**
     * 更新歌手信息
     *
     * @param artistUpdateDTO 歌手信息
     * @return 结果
     */
    Result updateArtist(ArtistUpdateDTO artistUpdateDTO);

    /**
     * 更新歌手头像
     *
     * @param artistId 歌手id
     * @param avatar   新头像文件
     * @return 结果
     */
    Result updateArtistAvatar(Long artistId, MultipartFile avatar);

    /**
     * 删除歌手
     *
     * @param artistId 歌手id
     * @return 结果
     */
    Result deleteArtist(Long artistId);

    /**
     * 批量删除歌手
     *
     * @param artistIds 歌手id列表
     * @return 结果
     */
    Result deleteArtists(List<Long> artistIds);

}

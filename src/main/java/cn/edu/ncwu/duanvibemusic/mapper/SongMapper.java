package cn.edu.ncwu.duanvibemusic.mapper;

import cn.edu.ncwu.duanvibemusic.model.dto.SongAdminVO;
import cn.edu.ncwu.duanvibemusic.model.entity.Song;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SongMapper extends BaseMapper<Song> {

    /**
     * 分页查询歌曲及其歌手名称
     *
     * @param page     分页参数
     * @param artistId 歌手 id
     * @param songName 歌名
     * @param album    专辑
     * @return 歌曲分页信息
     */
    IPage<SongAdminVO> getSongsWithArtistName(Page<SongAdminVO> page,
                                              @Param("artistId") Long artistId,
                                              @Param("songName") String songName,
                                              @Param("album") String album);

}

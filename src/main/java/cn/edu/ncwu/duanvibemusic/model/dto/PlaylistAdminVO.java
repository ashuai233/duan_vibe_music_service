package cn.edu.ncwu.duanvibemusic.model.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class PlaylistAdminVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 歌单 id
     */
    private Long playlistId;

    /**
     * 歌单标题
     */
    private String title;

    /**
     * 歌单封面 url
     */
    private String coverUrl;

    /**
     * 歌单风格
     */
    private String style;

    /**
     * 歌单简介
     */
    private String introduction;

}

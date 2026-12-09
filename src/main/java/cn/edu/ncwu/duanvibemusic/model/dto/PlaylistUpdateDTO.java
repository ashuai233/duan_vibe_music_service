package cn.edu.ncwu.duanvibemusic.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class PlaylistUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 歌单 id
     */
    @NotNull(message = "歌单id不能为空")
    private Long playlistId;

    /**
     * 歌单标题
     */
    @NotBlank(message = "歌单标题不能为空")
    @Size(max = 255, message = "歌单标题长度超出限制")
    private String title;

    /**
     * 歌单风格
     */
    @Size(max = 255, message = "歌单风格长度超出限制")
    private String style;

    /**
     * 歌单简介
     */
    private String introduction;

}

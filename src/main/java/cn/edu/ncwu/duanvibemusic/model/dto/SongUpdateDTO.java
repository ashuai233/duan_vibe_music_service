package cn.edu.ncwu.duanvibemusic.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

@Data
public class SongUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 歌曲 id
     */
    @NotNull(message = "歌曲id不能为空")
    private Long songId;

    /**
     * 歌手 id
     */
    @NotNull(message = "歌手id不能为空")
    private Long artistId;

    /**
     * 歌名
     */
    @NotBlank(message = "歌名不能为空")
    @Size(max = 255, message = "歌名长度超出限制")
    private String songName;

    /**
     * 专辑
     */
    @NotBlank(message = "专辑不能为空")
    @Size(max = 255, message = "专辑长度超出限制")
    private String album;

    /**
     * 歌曲风格，多个风格以逗号分隔
     */
    @Size(max = 255, message = "歌曲风格长度超出限制")
    private String style;

    /**
     * 歌曲发行时间
     */
    @NotNull(message = "发行时间不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate releaseTime;

}

package cn.edu.ncwu.duanvibemusic.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

@Data
public class ArtistUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 歌手 id
     */
    @NotNull(message = "歌手id不能为空")
    private Long artistId;

    /**
     * 歌手姓名
     */
    @NotBlank(message = "歌手姓名不能为空")
    @Size(max = 100, message = "歌手姓名长度超出限制")
    private String artistName;

    /**
     * 歌手性别：0-男，1-女，2-组合/乐队
     */
    @Min(value = 0, message = "歌手性别无效")
    @Max(value = 2, message = "歌手性别无效")
    private Integer gender;

    /**
     * 歌手出生日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate birth;

    /**
     * 歌手国籍
     */
    @Size(max = 30, message = "歌手国籍长度超出限制")
    private String area;

    /**
     * 歌手简介
     */
    @Size(max = 255, message = "歌手简介长度超出限制")
    private String introduction;

}

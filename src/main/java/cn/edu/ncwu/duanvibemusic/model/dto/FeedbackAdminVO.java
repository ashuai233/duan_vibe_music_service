package cn.edu.ncwu.duanvibemusic.model.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public class FeedbackAdminVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 反馈 id
     */
    private Long feedbackId;

    /**
     * 用户 id
     */
    private Long userId;

    /**
     * 反馈内容
     */
    private String feedback;

    /**
     * 反馈创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

}

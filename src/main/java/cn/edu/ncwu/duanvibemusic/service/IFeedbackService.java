package cn.edu.ncwu.duanvibemusic.service;

import cn.edu.ncwu.duanvibemusic.model.dto.FeedbackAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.FeedbackQueryDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Feedback;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

public interface IFeedbackService extends IService<Feedback> {

    /**
     * 分页查询反馈信息
     *
     * @param feedbackQueryDTO 反馈查询条件
     * @return 反馈分页信息
     */
    Result<PageResult<FeedbackAdminVO>> getAllFeedbacks(FeedbackQueryDTO feedbackQueryDTO);

    /**
     * 删除反馈
     *
     * @param feedbackId 反馈id
     * @return 结果
     */
    Result deleteFeedback(Long feedbackId);

    /**
     * 批量删除反馈
     *
     * @param feedbackIds 反馈id列表
     * @return 结果
     */
    Result deleteFeedbacks(List<Long> feedbackIds);

}

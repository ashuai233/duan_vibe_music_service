package cn.edu.ncwu.duanvibemusic.service.impl;

import cn.edu.ncwu.duanvibemusic.constant.MessageConstant;
import cn.edu.ncwu.duanvibemusic.mapper.FeedbackMapper;
import cn.edu.ncwu.duanvibemusic.model.dto.FeedbackAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.FeedbackQueryDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Feedback;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import cn.edu.ncwu.duanvibemusic.service.IFeedbackService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class FeedbackServiceImpl extends ServiceImpl<FeedbackMapper, Feedback> implements IFeedbackService {

    @Autowired
    private FeedbackMapper feedbackMapper;

    /**
     * 分页查询反馈信息
     *
     * @param feedbackQueryDTO 反馈查询条件
     * @return 反馈分页信息
     */
    @Override
    @Cacheable(cacheNames = "feedbackCache",
            key = "#feedbackQueryDTO.pageNum + '-' + #feedbackQueryDTO.pageSize + '-' + #feedbackQueryDTO.keyword")
    public Result<PageResult<FeedbackAdminVO>> getAllFeedbacks(FeedbackQueryDTO feedbackQueryDTO) {
        Page<Feedback> page = new Page<>(feedbackQueryDTO.getPageNum(), feedbackQueryDTO.getPageSize());

        LambdaQueryWrapper<Feedback> queryWrapper = Wrappers.<Feedback>lambdaQuery()
                .like(StringUtils.hasText(feedbackQueryDTO.getKeyword()),
                        Feedback::getFeedback, feedbackQueryDTO.getKeyword())
                .orderByDesc(Feedback::getCreateTime);

        IPage<Feedback> feedbackPage = feedbackMapper.selectPage(page, queryWrapper);

        List<FeedbackAdminVO> feedbackAdminVOList = feedbackPage.getRecords().stream()
                .map(feedback -> {
                    FeedbackAdminVO feedbackAdminVO = new FeedbackAdminVO();
                    BeanUtils.copyProperties(feedback, feedbackAdminVO);
                    return feedbackAdminVO;
                })
                .collect(Collectors.toList());

        return Result.success(new PageResult<>(feedbackPage.getTotal(), feedbackAdminVOList));
    }

    /**
     * 删除反馈
     *
     * @param feedbackId 反馈id
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "feedbackCache", allEntries = true)
    public Result deleteFeedback(Long feedbackId) {
        if (feedbackMapper.selectById(feedbackId) == null) {
            return Result.error(MessageConstant.FEEDBACK + MessageConstant.NOT_EXIST);
        }

        if (feedbackMapper.deleteById(feedbackId) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 批量删除反馈
     *
     * @param feedbackIds 反馈id列表
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "feedbackCache", allEntries = true)
    public Result deleteFeedbacks(List<Long> feedbackIds) {
        if (feedbackIds == null || feedbackIds.isEmpty()) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        if (feedbackMapper.deleteByIds(feedbackIds) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

}

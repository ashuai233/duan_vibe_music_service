package cn.edu.ncwu.duanvibemusic.service;

import cn.edu.ncwu.duanvibemusic.model.dto.BannerAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.BannerQueryDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Banner;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IBannerService extends IService<Banner> {

    /**
     * 分页查询轮播图信息
     *
     * @param bannerQueryDTO 轮播图查询条件
     * @return 轮播图分页信息
     */
    Result<PageResult<BannerAdminVO>> getAllBanners(BannerQueryDTO bannerQueryDTO);

    /**
     * 新增轮播图
     *
     * @param banner 轮播图文件
     * @return 结果
     */
    Result addBanner(MultipartFile banner);

    /**
     * 更新轮播图图片
     *
     * @param bannerId 轮播图id
     * @param banner   新轮播图文件
     * @return 结果
     */
    Result updateBanner(Long bannerId, MultipartFile banner);

    /**
     * 更新轮播图状态
     *
     * @param bannerId 轮播图id
     * @param status   轮播图状态：0-启用，1-禁用
     * @return 结果
     */
    Result updateBannerStatus(Long bannerId, Integer status);

    /**
     * 删除轮播图
     *
     * @param bannerId 轮播图id
     * @return 结果
     */
    Result deleteBanner(Long bannerId);

    /**
     * 批量删除轮播图
     *
     * @param bannerIds 轮播图id列表
     * @return 结果
     */
    Result deleteBanners(List<Long> bannerIds);

}

package cn.edu.ncwu.duanvibemusic.service.impl;

import cn.edu.ncwu.duanvibemusic.constant.MessageConstant;
import cn.edu.ncwu.duanvibemusic.mapper.BannerMapper;
import cn.edu.ncwu.duanvibemusic.model.dto.BannerAdminVO;
import cn.edu.ncwu.duanvibemusic.model.dto.BannerQueryDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Banner;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import cn.edu.ncwu.duanvibemusic.service.IBannerService;
import cn.edu.ncwu.duanvibemusic.service.MinioService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class BannerServiceImpl extends ServiceImpl<BannerMapper, Banner> implements IBannerService {

    /**
     * 轮播图状态：启用
     */
    private static final String STATUS_ENABLE = "ENABLE";

    /**
     * 轮播图状态：禁用
     */
    private static final String STATUS_DISABLE = "DISABLE";

    /**
     * MinIO 中轮播图所在目录
     */
    private static final String BANNER_FOLDER = "banners";

    @Autowired
    private BannerMapper bannerMapper;

    @Autowired
    private MinioService minioService;

    /**
     * 分页查询轮播图信息
     *
     * @param bannerQueryDTO 轮播图查询条件
     * @return 轮播图分页信息
     */
    @Override
    @Cacheable(cacheNames = "bannerCache",
            key = "#bannerQueryDTO.pageNum + '-' + #bannerQueryDTO.pageSize + '-' + #bannerQueryDTO.bannerStatus")
    public Result<PageResult<BannerAdminVO>> getAllBanners(BannerQueryDTO bannerQueryDTO) {
        Page<Banner> page = new Page<>(bannerQueryDTO.getPageNum(), bannerQueryDTO.getPageSize());

        LambdaQueryWrapper<Banner> queryWrapper = Wrappers.<Banner>lambdaQuery()
                .eq(bannerQueryDTO.getBannerStatus() != null, Banner::getStatus, bannerQueryDTO.getBannerStatus())
                .orderByDesc(Banner::getBannerId);

        IPage<Banner> bannerPage = bannerMapper.selectPage(page, queryWrapper);

        List<BannerAdminVO> bannerAdminVOList = bannerPage.getRecords().stream()
                .map(banner -> {
                    BannerAdminVO bannerAdminVO = new BannerAdminVO();
                    BeanUtils.copyProperties(banner, bannerAdminVO);
                    // 前端约定：字符串 ENABLE 表示启用，其余一律视为禁用
                    bannerAdminVO.setBannerStatus(Integer.valueOf(0).equals(banner.getStatus())
                            ? STATUS_ENABLE : STATUS_DISABLE);
                    return bannerAdminVO;
                })
                .collect(Collectors.toList());

        return Result.success(new PageResult<>(bannerPage.getTotal(), bannerAdminVOList));
    }

    /**
     * 新增轮播图：上传图片后插入记录，新增默认启用
     *
     * @param banner 轮播图文件
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "bannerCache", allEntries = true)
    public Result addBanner(MultipartFile banner) {
        if (banner == null || banner.isEmpty()) {
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        String bannerUrl;
        try {
            bannerUrl = minioService.uploadFile(banner, BANNER_FOLDER);
        } catch (Exception e) {
            log.error("上传轮播图失败", e);
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        // 新增默认启用（status=0）
        if (bannerMapper.insert(new Banner().setBannerUrl(bannerUrl).setStatus(0)) == 0) {
            deleteFileQuietly(bannerUrl);
            return Result.error(MessageConstant.ADD + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.ADD + MessageConstant.SUCCESS);
    }

    /**
     * 更新轮播图图片：先删除旧图片，再上传新图片，最后更新数据库
     *
     * @param bannerId 轮播图id
     * @param banner   新轮播图文件
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "bannerCache", allEntries = true)
    public Result updateBanner(Long bannerId, MultipartFile banner) {
        Banner bannerInDB = bannerMapper.selectById(bannerId);
        if (bannerInDB == null) {
            return Result.error(MessageConstant.BANNER + MessageConstant.NOT_EXIST);
        }
        if (banner == null || banner.isEmpty()) {
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        // 1. 先删除旧图片文件
        deleteFileQuietly(bannerInDB.getBannerUrl());

        // 2. 再上传新图片
        String bannerUrl;
        try {
            bannerUrl = minioService.uploadFile(banner, BANNER_FOLDER);
        } catch (Exception e) {
            log.error("上传轮播图失败，bannerId={}", bannerId, e);
            return Result.error(MessageConstant.FILE_UPLOAD + MessageConstant.FAILED);
        }

        // 3. 更新数据库；失败则清理刚上传的新文件
        if (bannerMapper.updateById(new Banner().setBannerId(bannerId).setBannerUrl(bannerUrl)) == 0) {
            deleteFileQuietly(bannerUrl);
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 更新轮播图状态
     *
     * @param bannerId 轮播图id
     * @param status   轮播图状态：0-启用，1-禁用
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "bannerCache", allEntries = true)
    public Result updateBannerStatus(Long bannerId, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            return Result.error(MessageConstant.BANNER_STATUS_INVALID);
        }

        if (bannerMapper.selectById(bannerId) == null) {
            return Result.error(MessageConstant.BANNER + MessageConstant.NOT_EXIST);
        }

        if (bannerMapper.updateById(new Banner().setBannerId(bannerId).setStatus(status)) == 0) {
            return Result.error(MessageConstant.UPDATE + MessageConstant.FAILED);
        }
        return Result.success(MessageConstant.UPDATE + MessageConstant.SUCCESS);
    }

    /**
     * 删除轮播图
     *
     * @param bannerId 轮播图id
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "bannerCache", allEntries = true)
    public Result deleteBanner(Long bannerId) {
        Banner banner = bannerMapper.selectById(bannerId);
        if (banner == null) {
            return Result.error(MessageConstant.BANNER + MessageConstant.NOT_EXIST);
        }

        if (bannerMapper.deleteById(bannerId) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        deleteFileQuietly(banner.getBannerUrl());
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 批量删除轮播图
     *
     * @param bannerIds 轮播图id列表
     * @return 结果
     */
    @Override
    @CacheEvict(cacheNames = "bannerCache", allEntries = true)
    public Result deleteBanners(List<Long> bannerIds) {
        if (bannerIds == null || bannerIds.isEmpty()) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        // 先查出图片地址，删除数据库记录后再清理 MinIO 文件
        List<Banner> banners = bannerMapper.selectByIds(bannerIds);
        if (bannerMapper.deleteByIds(bannerIds) == 0) {
            return Result.error(MessageConstant.DELETE + MessageConstant.FAILED);
        }

        banners.forEach(banner -> deleteFileQuietly(banner.getBannerUrl()));
        return Result.success(MessageConstant.DELETE + MessageConstant.SUCCESS);
    }

    /**
     * 删除 MinIO 文件，失败只记录日志，不影响接口返回
     *
     * @param fileUrl 文件地址
     */
    private void deleteFileQuietly(String fileUrl) {
        if (!StringUtils.hasText(fileUrl)) {
            return;
        }
        try {
            minioService.deleteFile(fileUrl);
        } catch (Exception e) {
            log.warn("删除轮播图文件失败，file={}", fileUrl, e);
        }
    }

}

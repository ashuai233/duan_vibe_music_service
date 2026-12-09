package cn.edu.ncwu.duanvibemusic.model.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class BannerAdminVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 轮播图 id
     */
    private Long bannerId;

    /**
     * 轮播图 url
     */
    private String bannerUrl;

    /**
     * 轮播图状态：ENABLE-启用，DISABLE-禁用
     */
    private String bannerStatus;

}

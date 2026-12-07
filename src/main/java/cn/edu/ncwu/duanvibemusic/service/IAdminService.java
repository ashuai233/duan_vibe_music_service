package cn.edu.ncwu.duanvibemusic.service;

import cn.edu.ncwu.duanvibemusic.model.dto.AdminDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.Admin;
import cn.edu.ncwu.duanvibemusic.result.Result;
import com.baomidou.mybatisplus.extension.service.IService;
import jakarta.validation.Valid;

public interface IAdminService extends IService<Admin> {


    /**
     *    管理员注册
     * @param adminDTO
     * @return
     */
    Result register(@Valid AdminDTO adminDTO);

    /**
     * 管理员登录
     * @param adminDTO
     * @return
     */
    Result login(@Valid AdminDTO adminDTO);

    Result logout(String token);
}
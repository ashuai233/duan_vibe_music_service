package cn.edu.ncwu.duanvibemusic.service;

import cn.edu.ncwu.duanvibemusic.model.dto.UserAddDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.UserDTO;
import cn.edu.ncwu.duanvibemusic.model.dto.UserManagementVO;
import cn.edu.ncwu.duanvibemusic.model.dto.UserSearchDTO;
import cn.edu.ncwu.duanvibemusic.model.entity.User;
import cn.edu.ncwu.duanvibemusic.result.PageResult;
import cn.edu.ncwu.duanvibemusic.result.Result;
import com.baomidou.mybatisplus.extension.service.IService;
import jakarta.validation.Valid;

import java.util.List;

public interface IUserService extends IService<User> {

    //获取所有用户数量
    Result<Long> getAllUsersCount();

    //获取所有用户
    Result<PageResult<UserManagementVO>> getAllUsers(UserSearchDTO userSearchDTO);

    //添加用户
    Result addUser(@Valid UserAddDTO userAddDTO);

    //更新用户信息
    Result updateUser(@Valid UserDTO userDTO);

    //修改用户状态
    Result updateUserStatus(Long userId, Integer userStatus);

    //删除用户
    Result deleteUser(Long userId);

    //批量删除用户
    Result deleteUsers(List<Long> userIds);
}

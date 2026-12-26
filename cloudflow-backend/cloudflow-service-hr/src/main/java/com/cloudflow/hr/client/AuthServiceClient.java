package com.cloudflow.hr.client;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.hr.client.dto.DeptCreateDTO;
import com.cloudflow.hr.client.dto.PostCreateDTO;
import com.cloudflow.hr.client.dto.UserCreateDTO;
import com.cloudflow.hr.client.dto.UserUpdateDTO;
import com.cloudflow.hr.client.fallback.AuthServiceFallbackFactory;
import com.cloudflow.hr.client.vo.DeptTreeVO;
import com.cloudflow.hr.client.vo.DeptVO;
import com.cloudflow.hr.client.vo.PostVO;
import com.cloudflow.hr.client.vo.UserVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Auth服务Feign客户端
 * 用于调用认证服务的部门、岗位、用户管理接口
 *
 * @author CloudFlow
 * @since 1.0.0
 */
@FeignClient(
    name = "cloudflow-auth",
    path = "/inner/auth",
    contextId = "hrAuthServiceClient",
    fallbackFactory = AuthServiceFallbackFactory.class
)
public interface AuthServiceClient {
    
    // ==================== 部门管理接口 ====================
    
    /**
     * 获取部门树
     *
     * @param tenantId 租户ID
     * @return 部门树列表
     */
    @GetMapping("/dept/tree")
    R<List<DeptTreeVO>> getDeptTree(@RequestParam("tenantId") Long tenantId);
    
    /**
     * 根据ID获取部门信息
     *
     * @param id 部门ID
     * @return 部门信息
     */
    @GetMapping("/dept/{id}")
    R<DeptVO> getDeptById(@PathVariable("id") Long id);
    
    /**
     * 创建部门
     *
     * @param dto 部门创建DTO
     * @return 部门ID
     */
    @PostMapping("/dept")
    R<Long> createDept(@RequestBody DeptCreateDTO dto);
    
    // ==================== 岗位管理接口 ====================
    
    /**
     * 获取岗位列表
     *
     * @param tenantId 租户ID
     * @return 岗位列表
     */
    @GetMapping("/post/list")
    R<List<PostVO>> getPostList(@RequestParam("tenantId") Long tenantId);
    
    /**
     * 根据ID获取岗位信息
     *
     * @param id 岗位ID
     * @return 岗位信息
     */
    @GetMapping("/post/{id}")
    R<PostVO> getPostById(@PathVariable("id") Long id);
    
    /**
     * 创建岗位
     *
     * @param dto 岗位创建DTO
     * @return 岗位ID
     */
    @PostMapping("/post")
    R<Long> createPost(@RequestBody PostCreateDTO dto);
    
    // ==================== 用户管理接口 ====================
    
    /**
     * 创建用户
     *
     * @param dto 用户创建DTO
     * @return 用户ID
     */
    @PostMapping("/user")
    R<Long> createUser(@RequestBody UserCreateDTO dto);

    /**
     * HR 唯一入职管道幂等开通系统登录账号
     *
     * @param dto 用户创建DTO
     * @return 用户ID
     */
    @PostMapping("/users/provision-from-hr")
    R<Long> provisionUserFromHr(@RequestBody UserCreateDTO dto);

    @GetMapping("/user/{id}")
    R<UserVO> getUserById(@PathVariable("id") Long id);

    @GetMapping("/user/by-username")
    R<UserVO> getUserByUserName(@RequestParam("userName") String userName);

    @PostMapping("/user/batch")
    R<List<UserVO>> batchGetUsers(@RequestBody List<Long> userIds);
    
    /**
     * 更新用户信息
     *
     * @param id  用户ID
     * @param dto 用户更新DTO
     * @return 操作结果
     */
    @PutMapping("/user/{id}")
    R<Void> updateUser(@PathVariable("id") Long id, @RequestBody UserUpdateDTO dto);

    /**
     * HR 员工调岗/档案修改后同步系统用户部门、岗位与基础联系方式
     *
     * @param userId 用户ID
     * @param dto    同步内容
     * @return 操作结果
     */
    @PutMapping("/users/{userId}/sync-profile")
    R<Void> syncUserProfile(@PathVariable("userId") Long userId, @RequestBody UserUpdateDTO dto);
    
    /**
     * 禁用用户（离职时调用）
     *
     * @param id 用户ID
     * @return 操作结果
     */
    @DeleteMapping("/user/{id}")
    R<Void> disableUser(@PathVariable("id") Long id);
}

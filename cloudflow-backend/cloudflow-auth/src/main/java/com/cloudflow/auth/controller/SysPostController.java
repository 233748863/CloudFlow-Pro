package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysPost;
import com.cloudflow.auth.domain.dto.SysPostSaveDTO;
import com.cloudflow.auth.domain.vo.SysPostVO;
import com.cloudflow.auth.service.ISysPostService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping({"/system/posts", "/system/post"})
@RequiredArgsConstructor
public class SysPostController {

    private final ISysPostService sysPostService;

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:post:list")
    public R<PageResult<SysPostVO>> list(
            @RequestParam(required = false) String postCode,
            @RequestParam(required = false) String postName,
            @RequestParam(required = false) String status,
            PageQuery pageQuery) {
        return R.ok(sysPostService.selectPostPage(postCode, postName, status, pageQuery));
    }

    @GetMapping("/{postId}")
    @SaCheckPermission("system:post:query")
    public R<SysPostVO> getInfo(@PathVariable("postId") Long postId) {
        SysPost post = sysPostService.getById(postId);
        return R.ok(post == null ? null : toVO(post));
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:post:add")
    public R<Void> add(@Valid @RequestBody SysPostSaveDTO dto) {
        SysPost post = toEntity(dto);
        if (!sysPostService.checkPostCodeUnique(post)) {
            return R.fail("新增岗位'" + post.getPostName() + "'失败，岗位编码已存在");
        }
        post.setCreateTime(LocalDateTime.now());
        sysPostService.save(post);
        return R.ok();
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:post:edit")
    public R<Void> edit(@Valid @RequestBody SysPostSaveDTO dto) {
        SysPost post = toEntity(dto);
        if (!sysPostService.checkPostCodeUnique(post)) {
            return R.fail("修改岗位'" + post.getPostName() + "'失败，岗位编码已存在");
        }
        post.setUpdateTime(LocalDateTime.now());
        sysPostService.updateById(post);
        return R.ok();
    }

    @DeleteMapping("/{postIds}")
    @SaCheckPermission("system:post:remove")
    public R<Void> remove(@PathVariable("postIds") Long[] postIds) {
        sysPostService.removeByIds(Arrays.asList(postIds));
        return R.ok();
    }

    @GetMapping("/optionselect")
    @SaCheckPermission("system:post:list")
    public R<List<SysPostVO>> optionselect() {
        return R.ok(sysPostService.selectActivePostOptions());
    }

    private SysPost toEntity(SysPostSaveDTO dto) {
        SysPost post = new SysPost();
        post.setPostId(dto.getPostId());
        post.setPostCode(dto.getPostCode());
        post.setPostName(dto.getPostName());
        post.setPostSort(dto.getPostSort());
        post.setStatus(dto.getStatus());
        post.setVersion(dto.getVersion());
        post.setRemark(dto.getRemark());
        return post;
    }

    private SysPostVO toVO(SysPost post) {
        SysPostVO vo = new SysPostVO();
        vo.setPostId(post.getPostId());
        vo.setPostCode(post.getPostCode());
        vo.setPostName(post.getPostName());
        vo.setPostSort(post.getPostSort());
        vo.setStatus(post.getStatus());
        vo.setVersion(post.getVersion());
        vo.setRemark(post.getRemark());
        vo.setCreateTime(post.getCreateTime());
        vo.setUpdateTime(post.getUpdateTime());
        return vo;
    }
}

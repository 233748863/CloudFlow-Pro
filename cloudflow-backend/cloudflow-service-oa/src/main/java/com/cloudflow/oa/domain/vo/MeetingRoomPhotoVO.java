package com.cloudflow.oa.domain.vo;

/**
 * 会议室照片上传结果视图
 */
public record MeetingRoomPhotoVO(
        String fileId,
        String fileName,
        Long size,
        String extension) {
}

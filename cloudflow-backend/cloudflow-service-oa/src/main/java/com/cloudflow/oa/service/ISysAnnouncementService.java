package com.cloudflow.oa.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.oa.domain.SysAnnouncement;
import com.cloudflow.oa.domain.vo.AnnouncementManagePageVO;
import com.cloudflow.oa.domain.vo.AnnouncementVO;
import com.cloudflow.oa.domain.vo.ReadStatsVO;

import java.util.List;

public interface ISysAnnouncementService extends IService<SysAnnouncement> {

    List<AnnouncementVO> getMyAnnouncements(Long userId);

    List<AnnouncementVO> getPublicAnnouncements(Integer limit);

    boolean readAnnouncement(Long announcementId, Long userId);

    boolean publish(SysAnnouncement announcement);

    AnnouncementManagePageVO getManageList(String title, String type, String status, Integer page, Integer size);

    boolean updateAnnouncement(SysAnnouncement announcement);

    boolean revokeAnnouncement(Long announcementId);

    boolean toggleTop(Long announcementId);

    ReadStatsVO getReadStats(Long announcementId);
}

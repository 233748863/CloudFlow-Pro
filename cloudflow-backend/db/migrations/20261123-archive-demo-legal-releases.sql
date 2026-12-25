UPDATE sys_legal_release AS demo_release
SET demo_release.status = 'ARCHIVED', demo_release.update_time = demo_release.update_time
WHERE demo_release.status = 'PUBLISHED'
  AND demo_release.tenant_id BETWEEN 100000 AND 100049
  AND demo_release.release_id - 30300000 - (demo_release.tenant_id - 100000) * 1000 BETWEEN 1 AND 50
  AND demo_release.release_code = CONCAT('CF-T', LPAD(demo_release.tenant_id - 100000, 2, '0'), '-',
      LPAD(demo_release.release_id - 30300000 - (demo_release.tenant_id - 100000) * 1000, 3, '0'))
  AND demo_release.title LIKE '%年度经营事项-%'
  AND EXISTS (
      SELECT 1 FROM sys_legal_document AS demo_document
      WHERE demo_document.document_id = demo_release.release_id - 100000
        AND demo_document.release_id = demo_release.release_id
        AND demo_document.tenant_id = demo_release.tenant_id
        AND demo_document.release_code = demo_release.release_code
        AND demo_document.title LIKE '%年度经营事项-%'
  );

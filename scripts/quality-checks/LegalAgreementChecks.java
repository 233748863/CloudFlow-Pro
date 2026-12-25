import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.mapper.SysLegalConsentMapper;
import com.cloudflow.auth.mapper.SysLegalDocumentMapper;
import com.cloudflow.auth.mapper.SysLegalReleaseMapper;
import com.cloudflow.auth.mapper.SysTenantMapper;
import com.cloudflow.auth.service.impl.LegalAgreementServiceImpl;
import com.cloudflow.common.core.exception.ServiceException;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.LocalCacheScope;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LegalAgreementChecks {
    private static final long TENANT = 100010L;
    private static final long OTHER_TENANT = 100011L;
    private static int checks;

    public static void main(String[] arguments) throws Exception {
        DriverManagerDataSource data = new DriverManagerDataSource(
                "jdbc:h2:mem:legal_agreement;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
        JdbcTemplate jdbc = new JdbcTemplate(data);
        String schema = Files.readString(Path.of(arguments[0]));
        for (String table : List.of("sys_tenant", "sys_legal_release", "sys_legal_document", "sys_legal_consent")) {
            Matcher create = Pattern.compile("(?ms)^CREATE TABLE " + table + "\\s*\\(.*?^\\) ENGINE=.*?;").matcher(schema);
            if (!create.find()) {
                throw new AssertionError("Rebuild schema is missing " + table);
            }
            jdbc.execute(create.group());
        }

        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setEnvironment(new Environment("legal-agreement", new JdbcTransactionFactory(), data));
        configuration.setLocalCacheScope(LocalCacheScope.STATEMENT);
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        configuration.addInterceptor(interceptor);
        configuration.addMapper(SysTenantMapper.class);
        configuration.addMapper(SysLegalReleaseMapper.class);
        configuration.addMapper(SysLegalDocumentMapper.class);
        configuration.addMapper(SysLegalConsentMapper.class);

        jdbc.update("INSERT INTO sys_tenant (tenant_id, tenant_code, tenant_name) VALUES (?, 'tenant-a', 'Tenant A'), (?, 'tenant-b', 'Tenant B')", TENANT, OTHER_TENANT);
        LocalDate today = LocalDate.now();
        release(jdbc, 1L, 0L, "shared", today.minusDays(1), "PUBLISHED", "Global terms");
        release(jdbc, 2L, 0L, "global-future", today.plusDays(1), "PUBLISHED", "Future global terms");
        release(jdbc, 3L, TENANT, "shared", today.plusDays(1), "PUBLISHED", "Future tenant terms");
        release(jdbc, 4L, TENANT, "archived", today, "ARCHIVED", "Archived tenant terms");
        release(jdbc, 5L, OTHER_TENANT, "other", today, "PUBLISHED", "Other tenant terms");

        SysTenant tenant = new SysTenant();
        tenant.setTenantId(TENANT);
        try (SqlSession session = new MybatisSqlSessionFactoryBuilder().build(configuration).openSession(true)) {
            Service service = new Service(session);
            check("shared".equals(service.getActiveRelease(null).getReleaseCode()), "future global release is excluded");
            check("shared".equals(service.getActiveRelease("tenant-a").getReleaseCode()), "future and archived tenant releases fall back to global");
            check("Global terms".equals(service.getDocument("tenant-a", " shared ", "terms").getTitle()), "a future release with the same code cannot shadow the global document");
            rejects(() -> service.getDocument("tenant-a", "global-future", "terms"), "future document is unavailable by code");
            rejects(() -> service.getDocument("tenant-a", "archived", "terms"), "archived document is unavailable by code");
            rejects(() -> service.getDocument("tenant-a", "other", "terms"), "a different tenant's document is unavailable by code");
            service.assertCurrentReleaseAccepted(tenant, " shared ");
            checks++;
            rejects(() -> service.assertCurrentReleaseAccepted(tenant, "archived"), "login rejects archived terms");
            SysUser user = new SysUser();
            user.setTenantId(TENANT);
            user.setUserId(100L);
            user.setUserName("legal-check-user");
            service.recordConsent(user, "shared", null, "LOGIN");
            String snapshot = jdbc.queryForObject("SELECT document_snapshot FROM sys_legal_consent WHERE user_id=100", String.class);
            check("{\"releaseCode\":\"shared\",\"documents\":\"terms:1\"}".equals(snapshot), "login records the same global document shown to the tenant");

            release(jdbc, 6L, TENANT, "tenant-older", today.minusDays(8), "PUBLISHED", "Older tenant terms");
            check("tenant-older".equals(service.getActiveRelease("tenant-a").getReleaseCode()), "effective tenant release takes priority over a newer global release");
            release(jdbc, 7L, TENANT, "tenant-today", today, "PUBLISHED", "Today's tenant terms");
            check("tenant-today".equals(service.getActiveRelease("tenant-a").getReleaseCode()), "effective date includes today");
            check("Today's tenant terms".equals(service.getDocument("tenant-a", "tenant-today", "terms").getTitle()), "tenant document matches the displayed release");
            service.assertCurrentReleaseAccepted(tenant, "tenant-today");
            checks++;
            rejects(() -> service.assertCurrentReleaseAccepted(tenant, "shared"), "login requires the current tenant release");
            check("other".equals(service.getActiveRelease("tenant-b").getReleaseCode()), "tenant selection stays isolated");
        }
        System.out.println("LEGAL_AGREEMENT_CHECKS passed=" + checks);
    }

    private static void release(JdbcTemplate jdbc, long id, long tenantId, String code, LocalDate date, String status, String title) {
        jdbc.update("INSERT INTO sys_legal_release (release_id, tenant_id, release_code, title, effective_date, status) VALUES (?, ?, ?, ?, ?, ?)",
                id, tenantId, code, title, date, status);
        jdbc.update("INSERT INTO sys_legal_document (document_id, release_id, tenant_id, release_code, doc_type, title, version) VALUES (?, ?, ?, ?, 'terms', ?, ?)",
                id, id, tenantId, code, title, Long.toString(id));
    }

    private static void check(boolean result, String name) {
        if (!result) {
            throw new AssertionError(name);
        }
        checks++;
    }

    private static void rejects(Runnable action, String name) {
        try {
            action.run();
        } catch (ServiceException expected) {
            checks++;
            return;
        }
        throw new AssertionError(name);
    }

    private static final class Service extends LegalAgreementServiceImpl {
        private Service(SqlSession session) {
            super(session.getMapper(SysLegalDocumentMapper.class), session.getMapper(SysLegalConsentMapper.class), session.getMapper(SysTenantMapper.class));
            baseMapper = session.getMapper(SysLegalReleaseMapper.class);
        }
    }
}

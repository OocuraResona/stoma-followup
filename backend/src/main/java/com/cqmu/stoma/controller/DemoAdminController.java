package com.cqmu.stoma.controller;

import com.cqmu.stoma.common.ApiResult;
import com.cqmu.stoma.common.BizException;
import com.cqmu.stoma.security.DataScopeService;
import com.cqmu.stoma.security.LoginUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【实训演示数据库一键重置控制器】
 * 仅供本地实训/答辩演示环境使用：管理员点击前端「重置数据库」后，
 * 后端直接使用 Spring 内置 JDBC ScriptUtils 按顺序重导 db/init.sql 与 db/patch_demo_data.sql，
 * 无需依赖本机 mysql.exe 命令行，1 秒内将 35 张表完整恢复到初始演示数据。
 *
 * 安全防护：
 * 1. 环境开关控制：stoma.demo.reset-enabled 默认在生产关闭，仅实训环境开启；
 * 2. 权限严格隔离：必须通过 DataScopeService.requireDepartmentAdmin 校验（仅 scope=2 管理员可调用）；
 * 3. 并发串行保护：加全局锁防止连点触发并发重建冲突。
 */
@RestController
@RequestMapping("/api/v1/admin/demo")
public class DemoAdminController {

    /** 串行锁：确保同一时刻只执行一次整库重建脚本 */
    private static final Object RESET_LOCK = new Object();

    private final DataSource dataSource;
    private final DataScopeService dataScopeService;

    @Value("${stoma.demo.reset-enabled:false}")
    private boolean resetEnabled;

    @Value("${stoma.demo.sql-dir:}")
    private String configuredSqlDir;

    public DemoAdminController(DataSource dataSource, DataScopeService dataScopeService) {
        this.dataSource = dataSource;
        this.dataScopeService = dataScopeService;
    }

    /**
     * 【接口：一键自动重导 SQL 恢复初始演示数据库】
     * 请求方式：POST
     * 完整地址：/api/v1/admin/demo/reset
     * 权限要求：仅本科室管理员（scope = 2）
     */
    @PostMapping("/reset")
    public ApiResult<Map<String, Object>> resetDemoDatabase() {
        if (!resetEnabled) {
            throw new BizException(40390, HttpStatus.FORBIDDEN, "当前环境未开启演示数据一键重置功能");
        }
        LoginUser current = dataScopeService.requireCurrentUser();
        dataScopeService.requireDepartmentAdmin(current);

        Path sqlDir = resolveSqlDir();
        Path initSql = sqlDir.resolve("init.sql");
        Path patchSql = sqlDir.resolve("patch_demo_data.sql");
        if (!Files.isRegularFile(initSql)) {
            throw new BizException(40490, HttpStatus.NOT_FOUND,
                    "未找到初始化脚本：" + initSql.toAbsolutePath());
        }

        List<String> executed = new ArrayList<>();
        synchronized (RESET_LOCK) {
            try (Connection conn = dataSource.getConnection()) {
                // 第 1 步：执行 35 张表建表与基础种子脚本 db/init.sql
                ScriptUtils.executeSqlScript(
                        conn,
                        new EncodedResource(new FileSystemResource(initSql.toFile()), StandardCharsets.UTF_8));
                executed.add("init.sql");

                // 第 2 步：若存在增量演示补丁脚本 db/patch_demo_data.sql，则顺次执行
                if (Files.isRegularFile(patchSql)) {
                    ScriptUtils.executeSqlScript(
                            conn,
                            new EncodedResource(new FileSystemResource(patchSql.toFile()), StandardCharsets.UTF_8));
                    executed.add("patch_demo_data.sql");
                }
            } catch (Exception e) {
                throw new BizException(50090, HttpStatus.INTERNAL_SERVER_ERROR,
                        "自动重导 SQL 失败：" + e.getMessage());
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reset", true);
        data.put("scripts", executed);
        data.put("resetAt", LocalDateTime.now().toString());
        return ApiResult.ok(data);
    }

    /**
     * 自动定位 db 目录：
     * 1. 若在配置中显式指定了 stoma.demo.sql-dir 则优先使用；
     * 2. 从 backend 目录启动 JAR 时优先查找 ../db；
     * 3. 从项目根目录启动时查找 ./db。
     */
    private Path resolveSqlDir() {
        List<Path> candidates = new ArrayList<>();
        if (configuredSqlDir != null && !configuredSqlDir.isBlank()) {
            candidates.add(Paths.get(configuredSqlDir.trim()));
        }
        candidates.add(Paths.get("..", "db"));
        candidates.add(Paths.get("db"));

        for (Path p : candidates) {
            if (Files.isRegularFile(p.resolve("init.sql"))) {
                return p.toAbsolutePath().normalize();
            }
        }
        return Paths.get("..", "db").toAbsolutePath().normalize();
    }
}

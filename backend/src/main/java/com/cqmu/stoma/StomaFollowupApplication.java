package com.cqmu.stoma;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 【后端总启动入口】
 * 当你在终端运行 `java -jar target\stoma-followup-backend-1.0.0.jar` 时，
 * Java 虚拟机会第一个找到并执行这个类里的 main() 方法。
 */
@SpringBootApplication                   // 1. 告诉 Java：这是一个 Spring Boot 项目，自动把所有配置、控制器、服务装配好
@EnableScheduling                        // 2. 开启定时任务开关（让 FollowupScheduler 里的每天巡检随访计划自动运行）
@MapperScan("com.cqmu.stoma.mapper")     // 3. 自动扫描 mapper 文件夹下全部 35 个数据库接口，不用手动一个个注册
public class StomaFollowupApplication {

    /**
     * Java 程序的唯一入口函数
     * 执行完 SpringApplication.run(...) 后，后端就会在 8080 端口启动并等待前端发请求
     */
    public static void main(String[] args) {
        SpringApplication.run(StomaFollowupApplication.class, args);
    }
}

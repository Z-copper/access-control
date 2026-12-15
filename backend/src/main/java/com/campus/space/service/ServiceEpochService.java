package com.campus.space.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campus.space.mapper.ServiceEpochMapper;
import com.campus.space.pojo.ServiceEpoch;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/** 服务运行轮次：启动时取得或创建当前 RUNNING 轮次，并定时刷新最近健康时间。 */
@Component
public class ServiceEpochService {

    private final ServiceEpochMapper mapper;
    private final String instanceToken = UUID.randomUUID().toString().replace("-", "");
    private volatile Long epochId;

    public ServiceEpochService(ServiceEpochMapper mapper) {
        this.mapper = mapper;
    }

    public synchronized Long currentEpochId() {
        if (epochId != null) {
            return epochId;
        }
        ServiceEpoch running = mapper.selectRunning();
        if (running != null) {
            epochId = running.getId();
            return epochId;
        }
        LocalDateTime now = LocalDateTime.now();
        ServiceEpoch epoch = new ServiceEpoch();
        epoch.setInstanceToken(instanceToken);
        epoch.setStatus("RUNNING");
        epoch.setStartedAt(now);
        epoch.setLastHealthyAt(now);
        try {
            mapper.insert(epoch);
            epochId = epoch.getId();
            return epochId;
        } catch (DuplicateKeyException ex) {
            ServiceEpoch again = mapper.selectRunning();
            if (again == null) {
                throw ex;
            }
            epochId = again.getId();
            return epochId;
        }
    }

    /** 刷新健康时间（独立事务自动提交），仅更新本实例使用的轮次。 */
    @Scheduled(fixedDelay = 30000, initialDelay = 30000)
    public void heartbeat() {
        Long id = epochId;
        if (id == null) {
            return;
        }
        mapper.update(null, new UpdateWrapper<ServiceEpoch>()
                .eq("id", id).eq("status", "RUNNING")
                .set("last_healthy_at", LocalDateTime.now()));
    }
}

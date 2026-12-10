package com.nbagm.league.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@Component
public class SeasonWriteGuard {
    private final Map<Object, ReentrantLock> locks = new ConcurrentHashMap<>();

    // Controllers hold this through the service's transaction commit or rollback.
    public <T> T run(Object key, Supplier<T> operation) {
        ReentrantLock lock = locks.computeIfAbsent(key, ignored -> new ReentrantLock());
        if (!lock.tryLock()) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "이 게임의 이전 작업을 저장하는 중입니다. 완료된 뒤 다시 시도하세요.");
        }
        try {
            return operation.get();
        } finally {
            lock.unlock();
        }
    }
}

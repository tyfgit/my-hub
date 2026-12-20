package com.myhub.api.common;

/**
 * 雪花 ID 生成器：41 位毫秒时间戳 + 10 位机器号 + 12 位序列号，时钟回拨时等待追平。
 * 应用侧生成主键，避免自增暴露业务规模并利于将来分库。
 */
public class SnowflakeIdGenerator {

	/** 自定义纪元：2024-01-01T00:00:00Z。 */
	private static final long EPOCH = 1704067200000L;

	private static final long WORKER_ID_BITS = 10L;

	private static final long SEQUENCE_BITS = 12L;

	private static final long MAX_WORKER_ID = ~(-1L << WORKER_ID_BITS);

	private static final long SEQUENCE_MASK = ~(-1L << SEQUENCE_BITS);

	private final long workerId;

	private long lastTimestamp = -1L;

	private long sequence = 0L;

	public SnowflakeIdGenerator(long workerId) {
		if (workerId < 0 || workerId > MAX_WORKER_ID) {
			throw new IllegalArgumentException("workerId must be within [0, " + MAX_WORKER_ID + "]");
		}
		this.workerId = workerId;
	}

	public synchronized long nextId() {
		long timestamp = System.currentTimeMillis();
		if (timestamp < lastTimestamp) {
			timestamp = waitUntil(lastTimestamp);
		}
		if (timestamp == lastTimestamp) {
			sequence = (sequence + 1) & SEQUENCE_MASK;
			if (sequence == 0) {
				timestamp = waitUntil(lastTimestamp + 1);
			}
		}
		else {
			sequence = 0L;
		}
		lastTimestamp = timestamp;
		return ((timestamp - EPOCH) << (WORKER_ID_BITS + SEQUENCE_BITS)) | (workerId << SEQUENCE_BITS) | sequence;
	}

	private long waitUntil(long target) {
		long now = System.currentTimeMillis();
		while (now < target) {
			Thread.onSpinWait();
			now = System.currentTimeMillis();
		}
		return now;
	}

}
package com.myhub.api.common;

import java.util.List;

/**
 * 统一分页出参：{ list, total, page, size }。
 */
public record PageResult<T>(List<T> list, long total, int page, int size) {

	public static final int DEFAULT_SIZE = 20;

	public static final int MAX_SIZE = 100;

	/**
	 * 规范化分页入参：page 从 1 起，size 默认 20、上限 100。
	 */
	public static int normalizePage(int page) {
		return Math.max(page, 1);
	}

	public static int normalizeSize(int size) {
		if (size <= 0) {
			return DEFAULT_SIZE;
		}
		return Math.min(size, MAX_SIZE);
	}

	public static <T> PageResult<T> of(List<T> list, long total, int page, int size) {
		return new PageResult<>(list, total, normalizePage(page), normalizeSize(size));
	}

}
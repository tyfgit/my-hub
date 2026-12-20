package com.myhub.api.system.permission.domain;

/**
 * 权限类型：MENU 菜单、BUTTON 按钮、API 接口。
 */
public enum PermissionType {

	MENU, BUTTON, API;

	public static PermissionType fromCode(String code) {
		return PermissionType.valueOf(code);
	}

}
package com.myhub.api.system.auth.infrastructure.persistence;

import com.myhub.api.common.BaseJpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * sys_login_log JPA 映射。
 */
@Entity
@Table(name = "sys_login_log")
public class LoginLogJpaEntity extends BaseJpaEntity {

	@Id
	@Column(name = "id")
	private Long id;

	@Column(name = "user_id")
	private Long userId;

	@Column(name = "username_masked", nullable = false, length = 64)
	private String usernameMasked;

	@Column(name = "action", nullable = false, length = 32)
	private String action;

	@Column(name = "login_type", length = 32)
	private String loginType;

	@Column(name = "client_type", length = 16)
	private String clientType;

	@Column(name = "ip", length = 45)
	private String ip;

	@Column(name = "ua", length = 512)
	private String ua;

	@Column(name = "result", nullable = false, length = 16)
	private String result;

	@Column(name = "failure_code", length = 16)
	private String failureCode;

	@Column(name = "detail", length = 255)
	private String detail;

	@Column(name = "deleted", nullable = false)
	private Byte deleted;

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public Long getUserId() {
		return userId;
	}

	public void setUserId(Long userId) {
		this.userId = userId;
	}

	public String getUsernameMasked() {
		return usernameMasked;
	}

	public void setUsernameMasked(String usernameMasked) {
		this.usernameMasked = usernameMasked;
	}

	public String getAction() {
		return action;
	}

	public void setAction(String action) {
		this.action = action;
	}

	public String getLoginType() {
		return loginType;
	}

	public void setLoginType(String loginType) {
		this.loginType = loginType;
	}

	public String getClientType() {
		return clientType;
	}

	public void setClientType(String clientType) {
		this.clientType = clientType;
	}

	public String getIp() {
		return ip;
	}

	public void setIp(String ip) {
		this.ip = ip;
	}

	public String getUa() {
		return ua;
	}

	public void setUa(String ua) {
		this.ua = ua;
	}

	public String getResult() {
		return result;
	}

	public void setResult(String result) {
		this.result = result;
	}

	public String getFailureCode() {
		return failureCode;
	}

	public void setFailureCode(String failureCode) {
		this.failureCode = failureCode;
	}

	public String getDetail() {
		return detail;
	}

	public void setDetail(String detail) {
		this.detail = detail;
	}

	public Byte getDeleted() {
		return deleted;
	}

	public void setDeleted(Byte deleted) {
		this.deleted = deleted;
	}

}
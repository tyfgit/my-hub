package com.myhub.api.system.admin.application;

import com.myhub.api.common.BusinessException;
import com.myhub.api.common.ErrorCode;
import com.myhub.api.common.PageResult;
import com.myhub.api.system.auth.application.LoginLogService;
import com.myhub.api.system.auth.application.PasswordFacade;
import com.myhub.api.system.auth.application.TokenService;
import com.myhub.api.system.permission.application.PermissionFacade;
import com.myhub.api.system.role.application.RoleFacade;
import com.myhub.api.system.user.application.UserFacade;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-21T02:00:00Z"), ZoneId.of("Asia/Shanghai"));

	@Mock
	private UserFacade userFacade;

	@Mock
	private RoleFacade roleFacade;

	@Mock
	private PermissionFacade permissionFacade;

	@Mock
	private PasswordFacade passwordFacade;

	@Mock
	private TokenService tokenService;

	@Mock
	private LoginLogService loginLogService;

	private UserAdminService userAdminService;

	private RoleAdminService roleAdminService;

	private PermissionAdminService permissionAdminService;

	@BeforeEach
	void setUp() {
		userAdminService = new UserAdminService(userFacade, roleFacade, passwordFacade, tokenService, loginLogService,
				CLOCK);
		roleAdminService = new RoleAdminService(roleFacade, permissionFacade, userFacade, loginLogService);
		permissionAdminService = new PermissionAdminService(permissionFacade, userFacade, loginLogService);
	}

	private static UserFacade.UserAccount account(long id, String status) {
		return new UserFacade.UserAccount(id, "nick", null, status, false, 1L, null,
				LocalDateTime.of(2026, 12, 1, 10, 0));
	}

	/**
	 * 依次返回给定账户快照（后续调用重复最后一个），用于“变更前/变更后再读取”的场景。
	 */
	private void stubUser(long id, UserFacade.UserAccount... accounts) {
		Optional<UserFacade.UserAccount>[] sequence = java.util.Arrays.stream(accounts)
			.map(Optional::of)
			.toArray(Optional[]::new);
		lenient().when(userFacade.findById(id)).thenReturn(sequence[0], java.util.Arrays.copyOfRange(sequence, 1,
				sequence.length));
		lenient().when(userFacade.listIdentities(id))
			.thenReturn(List.of(new UserFacade.IdentityView(1L, "password", "alice", null, null)));
		lenient().when(roleFacade.findRoleIdsByUserId(id)).thenReturn(List.of());
		lenient().when(roleFacade.findRolesByIds(any())).thenReturn(List.of());
	}

	private static RoleFacade.RoleView role(long id, boolean builtin, String status) {
		return new RoleFacade.RoleView(id, "OPS", "运营", 1, builtin, status, "NORMAL".equals(status), null,
				LocalDateTime.of(2026, 12, 1, 10, 0));
	}

	@Test
	void cannotDisableSelf() {
		stubUser(7L, account(7L, "NORMAL"));
		assertThatThrownBy(() -> userAdminService.changeStatus(7L, "DISABLED", 7L, "127.0.0.1", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BAD_REQUEST));
		verify(tokenService, never()).kickAll(anyLong());
		verify(userFacade, never()).changeStatus(anyLong(), anyString());
	}

	@Test
	void cannotDeleteSelf() {
		stubUser(7L, account(7L, "NORMAL"));
		assertThatThrownBy(() -> userAdminService.delete(7L, 7L, "127.0.0.1", "ua"))
			.isInstanceOf(BusinessException.class);
		verify(tokenService, never()).kickAll(anyLong());
		verify(userFacade, never()).softDeleteUser(anyLong());
	}

	@Test
	void disableUserKicksSessionsAndBumpsVersion() {
		stubUser(8L, account(8L, "NORMAL"), account(8L, "DISABLED"));

		userAdminService.changeStatus(8L, "DISABLED", 1L, "127.0.0.1", "ua");

		verify(userFacade).changeStatus(8L, "DISABLED");
		verify(tokenService).kickAll(8L);
		verify(userFacade).bumpPermissionVersion(8L);
		verify(loginLogService).recordAdminChange(eq(8L), eq("alice"), eq("USER"), anyString(), eq("127.0.0.1"),
				eq("ua"));
	}

	@Test
	void enableUserDoesNotKickSessions() {
		stubUser(8L, account(8L, "DISABLED"), account(8L, "NORMAL"));

		userAdminService.changeStatus(8L, "NORMAL", 1L, "127.0.0.1", "ua");

		verify(userFacade).changeStatus(8L, "NORMAL");
		verify(tokenService, never()).kickAll(anyLong());
		verify(userFacade, never()).bumpPermissionVersion(anyLong());
	}

	@Test
	void assignRolesBumpsVersionAndAuditsOnlyWhenChanged() {
		stubUser(8L, account(8L, "NORMAL"));
		when(roleFacade.findRolesByIds(List.of(3L))).thenReturn(List.of(role(3L, false, "NORMAL")));
		when(roleFacade.assignRolesToUser(8L, List.of(3L))).thenReturn(true);

		userAdminService.assignRoles(8L, List.of(3L, 3L), 1L, "ip", "ua");

		verify(roleFacade).assignRolesToUser(8L, List.of(3L));
		verify(userFacade).bumpPermissionVersion(8L);
		verify(loginLogService).recordAdminChange(eq(8L), eq("alice"), eq("USER"), eq("分配角色：OPS"), eq("ip"),
				eq("ua"));
	}

	@Test
	void assignRolesNoChangeSkipsBumpAndAudit() {
		stubUser(8L, account(8L, "NORMAL"));
		when(roleFacade.findRolesByIds(List.of(3L))).thenReturn(List.of(role(3L, false, "NORMAL")));
		when(roleFacade.assignRolesToUser(8L, List.of(3L))).thenReturn(false);

		userAdminService.assignRoles(8L, List.of(3L), 1L, "ip", "ua");

		verify(userFacade, never()).bumpPermissionVersion(anyLong());
		verify(loginLogService, never()).recordAdminChange(any(), any(), any(), any(), any(), any());
	}

	@Test
	void assignRolesRejectsUnknownRole() {
		stubUser(8L, account(8L, "NORMAL"));
		when(roleFacade.findRolesByIds(List.of(99L))).thenReturn(List.of());

		assertThatThrownBy(() -> userAdminService.assignRoles(8L, List.of(99L), 1L, "ip", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.ROLE_NOT_FOUND));
	}

	@Test
	void createUserRejectsUnknownRole() {
		when(passwordFacade.validateAndNormalizeUsername("bob")).thenReturn("bob");
		when(roleFacade.findRolesByIds(List.of(99L))).thenReturn(List.of());

		UserAdminService.CreateUserCommand command = new UserAdminService.CreateUserCommand("bob", "Passw0rd!x",
				"Bob", null, List.of(99L));

		assertThatThrownBy(() -> userAdminService.create(command, 1L, "ip", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.ROLE_NOT_FOUND));
		verify(userFacade, never()).createUser(any());
	}

	@Test
	void builtinRoleCannotBeAssignedPermissions() {
		when(roleFacade.findRoleById(1L)).thenReturn(Optional.of(role(1L, true, "NORMAL")));

		assertThatThrownBy(() -> roleAdminService.assignPermissions(1L, List.of(10L), "ip", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.BUILTIN_ROLE));
		verify(permissionFacade, never()).replaceRolePermissions(anyLong(), any());
	}

	@Test
	void assignPermissionsBumpsAllUsersOfRoleWhenChanged() {
		when(roleFacade.findRoleById(3L)).thenReturn(Optional.of(role(3L, false, "NORMAL")));
		when(permissionFacade.replaceRolePermissions(3L, List.of(10L))).thenReturn(true);
		when(roleFacade.findUserIdsByRoleId(3L)).thenReturn(List.of(11L, 12L));
		when(permissionFacade.findPermissionIdsByRoleId(3L)).thenReturn(List.of(10L));

		List<Long> result = roleAdminService.assignPermissions(3L, List.of(10L, 10L), "ip", "ua");

		assertThat(result).containsExactly(10L);
		verify(userFacade).bumpPermissionVersion(11L);
		verify(userFacade).bumpPermissionVersion(12L);
		verify(loginLogService).recordAdminChange(eq(null), eq("OPS"), eq("ROLE"), anyString(), eq("ip"), eq("ua"));
	}

	@Test
	void assignPermissionsUnchangedDoesNotBump() {
		when(roleFacade.findRoleById(3L)).thenReturn(Optional.of(role(3L, false, "NORMAL")));
		when(permissionFacade.replaceRolePermissions(3L, List.of())).thenReturn(false);
		when(permissionFacade.findPermissionIdsByRoleId(3L)).thenReturn(List.of());

		roleAdminService.assignPermissions(3L, List.of(), "ip", "ua");

		verify(userFacade, never()).bumpPermissionVersion(anyLong());
	}

	@Test
	void updateRoleStatusChangeBumpsUsers() {
		RoleFacade.RoleView enabled = role(3L, false, "NORMAL");
		RoleFacade.RoleView disabled = role(3L, false, "DISABLED");
		when(roleFacade.findRoleById(3L)).thenReturn(Optional.of(enabled));
		when(roleFacade.updateRole(3L, "运营", 1, "DISABLED", null)).thenReturn(disabled);
		when(roleFacade.findUserIdsByRoleId(3L)).thenReturn(List.of(11L));
		when(roleFacade.countUsersByRoleId(3L)).thenReturn(1L);

		RoleAdminService.RoleAdminView view = roleAdminService.update(3L, "运营", 1, "DISABLED", null, "ip", "ua");

		assertThat(view.enabled()).isFalse();
		verify(userFacade).bumpPermissionVersion(11L);
	}

	@Test
	void updateRoleWithoutStatusChangeDoesNotBump() {
		RoleFacade.RoleView role = role(3L, false, "NORMAL");
		when(roleFacade.findRoleById(3L)).thenReturn(Optional.of(role));
		when(roleFacade.updateRole(3L, "运营2", 2, "NORMAL", "r")).thenReturn(role);
		when(roleFacade.countUsersByRoleId(3L)).thenReturn(0L);

		roleAdminService.update(3L, "运营2", 2, "NORMAL", "r", "ip", "ua");

		verify(userFacade, never()).bumpPermissionVersion(anyLong());
	}

	@Test
	void deleteRoleExistsInFacadeThenCleansPermissions() {
		when(roleFacade.findRoleById(3L)).thenReturn(Optional.of(role(3L, false, "NORMAL")));

		roleAdminService.delete(3L, "ip", "ua");

		verify(roleFacade).deleteRole(3L);
		verify(permissionFacade).removeAllPermissionsForRole(3L);
	}

	@Test
	void permissionWriteBumpsAllUsersAndAudits() {
		PermissionFacade.PermissionInput input = new PermissionFacade.PermissionInput(0L, "MENU", "system:test",
				"测试", "/system/test", "x", "icon", 1, true);
		PermissionFacade.PermissionView created = new PermissionFacade.PermissionView(20L, 0L, "MENU", "system:test",
				"测试", "/system/test", "x", "icon", 1, true, LocalDateTime.of(2026, 12, 1, 10, 0));
		when(permissionFacade.createPermission(input)).thenReturn(created);

		PermissionFacade.PermissionView result = permissionAdminService.create(input, "ip", "ua");

		assertThat(result.code()).isEqualTo("system:test");
		verify(userFacade).bumpAllPermissionVersions();
		verify(loginLogService).recordAdminChange(eq(null), eq("system:test"), eq("PERMISSION"), anyString(),
				eq("ip"), eq("ua"));
	}

	@Test
	void permissionDeleteNotFoundFailsBeforeBump() {
		when(permissionFacade.findById(404L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> permissionAdminService.delete(404L, "ip", "ua"))
			.isInstanceOf(BusinessException.class)
			.satisfies(
					ex -> assertThat(((BusinessException) ex).errorCode()).isEqualTo(ErrorCode.PERMISSION_NOT_FOUND));
		verify(userFacade, never()).bumpAllPermissionVersions();
	}

	@Test
	void permissionTreeGroupsByParent() {
		PermissionFacade.PermissionView root = new PermissionFacade.PermissionView(1L, 0L, "MENU", "system",
				"系统", "/system", null, null, 1, true, LocalDateTime.now());
		PermissionFacade.PermissionView child = new PermissionFacade.PermissionView(2L, 1L, "MENU",
				"system:user:list", "用户管理", "/system/users", null, null, 1, true, LocalDateTime.now());
		when(permissionFacade.findAll()).thenReturn(List.of(root, child));

		List<PermissionAdminService.PermissionTreeNode> tree = permissionAdminService.tree();

		assertThat(tree).hasSize(1);
		assertThat(tree.get(0).permission().id()).isEqualTo(1L);
		assertThat(tree.get(0).children()).hasSize(1);
		assertThat(tree.get(0).children().get(0).permission().id()).isEqualTo(2L);
	}

	@Test
	void searchWrapsFacadePage() {
		UserFacade.UserAccount user = account(5L, "NORMAL");
		when(userFacade.searchUsers("ali", null, 1, 20)).thenReturn(PageResult.of(List.of(user), 1, 1, 20));
		stubUser(5L, user);

		PageResult<UserAdminService.UserAdminView> result = userAdminService.search("ali", null, 1, 20);

		assertThat(result.list()).hasSize(1);
		assertThat(result.list().get(0).username()).isEqualTo("alice");
		verify(userFacade, times(1)).listIdentities(5L);
	}

}
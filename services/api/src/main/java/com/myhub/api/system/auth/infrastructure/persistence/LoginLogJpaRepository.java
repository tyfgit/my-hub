package com.myhub.api.system.auth.infrastructure.persistence;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

/**
 * sys_login_log 数据访问。
 */
public interface LoginLogJpaRepository extends JpaRepository<LoginLogJpaEntity, Long> {

	@Query("""
			select l from LoginLogJpaEntity l
			where l.deleted = 0
			  and (:userId is null or l.userId = :userId)
			  and (:action is null or l.action = :action)
			  and (:result is null or l.result = :result)
			  and (:keyword is null or l.usernameMasked like concat('%', :keyword, '%'))
			""")
	Page<LoginLogJpaEntity> search(@Param("userId") Long userId, @Param("action") String action,
			@Param("result") String result, @Param("keyword") String keyword, Pageable pageable);

	long countByCreatedAtBeforeAndDeleted(LocalDateTime before, Byte deleted);

}
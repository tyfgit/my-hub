package com.myhub.api;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 架构边界规则（docs/standards/03-后端模块与开发规范.md BE-1..BE-5）。
 */
class ArchitectureTest {

	private static final String BUSINESS = "com.myhub.api.system..";

	private static final Set<String> MODULES = Set.of("user", "role", "permission", "auth", "admin");

	private static JavaClasses classes;

	@BeforeAll
	static void importClasses() {
		classes = new ClassFileImporter().importPackages("com.myhub.api");
	}

	@Test
	void domain_isPureJava_withoutFrameworkDependencies() {
		ArchRule rule = classes().that()
			.resideInAPackage("com.myhub.api.system..domain..")
			.should()
			.onlyDependOnClassesThat()
			.resideInAnyPackage("java..", "com.myhub.api.system..domain..", "com.myhub.api.common..");
		rule.check(classes);
	}

	@Test
	void api_layer_doesNotAccessDomainOrInfrastructure() {
		// 当前阶段（M1b）尚无 api 层类，允许空匹配；M2 起该规则实际生效
		ArchRule rule = noClasses().that()
			.resideInAPackage("com.myhub.api.system..api..")
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage("com.myhub.api.system..domain..", "com.myhub.api.system..infrastructure..")
			.allowEmptyShould(true);
		rule.check(classes);
	}

	@Test
	void application_layer_doesNotAccessInfrastructure() {
		ArchRule rule = noClasses().that()
			.resideInAPackage("com.myhub.api.system..application..")
			.should()
			.dependOnClassesThat()
			.resideInAPackage("com.myhub.api.system..infrastructure..");
		rule.check(classes);
	}

	@Test
	void infrastructure_isOnlyAccessedWithinItself() {
		ArchRule rule = classes().that()
			.resideInAPackage("com.myhub.api.system..infrastructure..")
			.should()
			.onlyBeAccessed()
			.byAnyPackage("com.myhub.api.system..infrastructure..");
		rule.check(classes);
	}

	@Test
	void commonAndConfig_doNotDependOnBusinessModules() {
		ArchRule rule = noClasses().that()
			.resideInAnyPackage("com.myhub.api.common..", "com.myhub.api.config..")
			.should()
			.dependOnClassesThat()
			.resideInAPackage(BUSINESS);
		rule.check(classes);
	}

	@Test
	void modules_onlyAccessOtherModulesThroughApplicationFacade() {
		crossModuleInternalAccess().check(classes);
	}

	private static ArchRule crossModuleInternalAccess() {
		return classes().should(new com.tngtech.archunit.lang.ArchCondition<JavaClass>(
				"only access other modules through their application facade") {
			@Override
			public void check(JavaClass source, ConditionEvents events) {
				String srcModule = moduleOf(source.getPackageName());
				if (srcModule == null) {
					return;
				}
				for (Dependency dependency : source.getDirectDependenciesFromSelf()) {
					JavaClass target = dependency.getTargetClass();
					String[] parts = target.getPackageName().split("\\.");
					if (parts.length < 6) {
						continue;
					}
					String tgtModule = moduleOf(target.getPackageName());
					if (tgtModule == null || tgtModule.equals(srcModule)) {
						continue;
					}
					String tgtLayer = parts[5];
					if (tgtLayer.equals("domain") || tgtLayer.equals("infrastructure")) {
						events.add(SimpleConditionEvent.violated(dependency,
								source.getName() + " accesses internal class " + target.getName()
										+ " of module " + tgtModule + "; use its application facade instead"));
					}
				}
			}
		});
	}

	private static String moduleOf(String packageName) {
		String[] parts = packageName.split("\\.");
		if (parts.length >= 5 && parts[0].equals("com") && parts[1].equals("myhub") && parts[2].equals("api")
				&& parts[3].equals("system") && MODULES.contains(parts[4])) {
			return parts[4];
		}
		return null;
	}

}
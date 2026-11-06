package io.emporium.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.RestController;

class ArchitectureTest {

    private static final String ROOT = "io.emporium";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @ParameterizedTest
    @ValueSource(strings = {"catalog", "imports", "search", "ordering", "payments", "security"})
    void otherModulesUseAModuleOnlyThroughItsApiPackage(String module) {
        String modulePackage = ROOT + "." + module + "..";
        noClasses()
                .that()
                .resideOutsideOfPackage(modulePackage)
                .should()
                .dependOnClassesThat(
                        resideInAPackage(modulePackage).and(not(resideInAPackage(ROOT + "." + module + ".api.."))))
                .because("modules may only collaborate through published api packages")
                .check(CLASSES);
    }

    @Test
    void modulesHaveNoCycles() {
        slices().matching(ROOT + ".(*)..").should().beFreeOfCycles().check(CLASSES);
    }

    @Test
    void theSharedKernelDependsOnNoFeatureModule() {
        noClasses()
                .that()
                .resideInAPackage(ROOT + ".shared..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        ROOT + ".catalog..",
                        ROOT + ".imports..",
                        ROOT + ".search..",
                        ROOT + ".ordering..",
                        ROOT + ".payments..",
                        ROOT + ".security..")
                .check(CLASSES);
    }

    @Test
    void domainCodeIsFrameworkFree() {
        noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "..application..", "..infrastructure..", "..web..", "org.springframework..", "jakarta..")
                .check(CLASSES);
    }

    @Test
    void applicationServicesDoNotReachIntoAdapters() {
        noClasses()
                .that()
                .resideInAPackage("..application..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..infrastructure..", "..web..")
                .check(CLASSES);
    }

    @Test
    void onlyInfrastructureTalksToTheDatabase() {
        noClasses()
                .that()
                .resideOutsideOfPackage("..infrastructure..")
                .should()
                .dependOnClassesThat()
                .belongToAnyOf(JdbcClient.class, NamedParameterJdbcTemplate.class)
                .check(CLASSES);
    }

    @Test
    void controllersLiveInWebAdapters() {
        classes()
                .that()
                .areAnnotatedWith(RestController.class)
                .should()
                .resideInAnyPackage("..web..", ROOT + ".security..")
                .check(CLASSES);
    }
}

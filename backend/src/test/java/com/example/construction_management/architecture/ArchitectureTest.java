package com.example.construction_management.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;
import static org.assertj.core.api.Assertions.assertThat;

/** AC F3, F1, D9: ranh giới giữa các lớp. */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "com.example.construction_management";

    private static final String PRE_AUTHORIZE = "org.springframework.security.access.prepost.PreAuthorize";

    @ArchTest
    static final ArchRule controllersDoNotUseRepositories = noClasses()
            .that().areAnnotatedWith(RestController.class)
            .should().dependOnClassesThat().haveSimpleNameEndingWith("Repository");

    @ArchTest
    static final ArchRule controllersNeverReturnEntitiesHoldingPersonalData = methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith(RestController.class)
            .should(new ArchCondition<JavaMethod>("không trả entity có dữ liệu cá nhân, kể cả trong generic") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    boolean returnsPersonalData = method.getReturnType().getAllInvolvedRawTypes().stream()
                            .map(JavaClass::getName)
                            .anyMatch(name -> name.startsWith(ROOT + ".identity.domain.")
                                    || name.equals(ROOT + ".entity.Employee") || name.equals(ROOT + ".entity.Salary"));
                    if (returnsPersonalData) {
                        events.add(SimpleConditionEvent.violated(method, method.getFullName() + " trả entity có dữ liệu cá nhân"));
                    }
                }
            });

    @ArchTest
    static final ArchRule identityHasExactlyFourLayers = classes()
            .that().resideInAPackage(ROOT + ".identity..")
            .should().resideInAnyPackage(ROOT + ".identity.api..", ROOT + ".identity.application..",
                    ROOT + ".identity.domain..", ROOT + ".identity.infrastructure..");

    @ArchTest
    static final ArchRule identityCoreDoesNotDependOnTheOuterLayers = noClasses()
            .that().resideInAnyPackage(ROOT + ".identity.application..", ROOT + ".identity.domain..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(ROOT + ".identity.api..", ROOT + ".identity.infrastructure..");

    @ArchTest
    static final ArchRule identityDomainDoesNotDependOnApplication = noClasses()
            .that().resideInAPackage(ROOT + ".identity.domain..")
            .should().dependOnClassesThat().resideInAPackage(ROOT + ".identity.application..");

    @ArchTest
    static final ArchRule sharedDoesNotDependOnBusinessPackages = noClasses()
            .that().resideInAPackage(ROOT + ".shared..")
            .should().dependOnClassesThat().resideInAnyPackage(ROOT + ".identity..", ROOT + ".controller..",
                    ROOT + ".service..", ROOT + ".repository..", ROOT + ".entity..", ROOT + ".mapper..");

    @ArchTest
    static final ArchRule onlyIdentityInfrastructureReadsTheSecurityContext = noClasses()
            .that().resideOutsideOfPackage(ROOT + ".identity.infrastructure..")
            .should().dependOnClassesThat()
            .haveFullyQualifiedName("org.springframework.security.core.context.SecurityContextHolder");

    @ArchTest
    static final ArchRule noClassUsesPreAuthorize = noClasses()
            .should().beAnnotatedWith(PRE_AUTHORIZE);

    @ArchTest
    static final ArchRule noMethodUsesPreAuthorize = methods()
            .should().notBeAnnotatedWith(PRE_AUTHORIZE);

    @ArchTest
    static final ArchRule nothingWritesToStandardStreams = NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static void theRulesLookAtRealControllers(JavaClasses classes) {
        assertThat(classes.stream().filter(type -> type.isAnnotatedWith(RestController.class))).isNotEmpty();
    }

    @Test
    void theOldWarehouseRoleNameIsGoneFromTheCode() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            assertThat(files.filter(file -> file.toString().endsWith(".java")).filter(file -> contains(file,
                    "WAREHOUSE_MANAGER"))).isEmpty();
        }
    }

    private static boolean contains(Path file, String text) {
        try {
            return Files.readString(file).contains(text);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}

package com.example.construction_management.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Ranh giới của gói inventory: bốn lớp, lõi không biết vỏ, phần đơn hàng không biết kho. */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class StockArchitectureTest {

    private static final String INVENTORY = ArchitectureTest.ROOT + ".inventory";

    @ArchTest
    static final ArchRule inventoryHasExactlyFourLayers = classes()
            .that().resideInAPackage(INVENTORY + "..")
            .should().resideInAnyPackage(INVENTORY + ".api..", INVENTORY + ".application..",
                    INVENTORY + ".domain..", INVENTORY + ".infrastructure..");

    @ArchTest
    static final ArchRule inventoryCoreDoesNotDependOnTheOuterLayers = noClasses()
            .that().resideInAnyPackage(INVENTORY + ".application..", INVENTORY + ".domain..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(INVENTORY + ".api..", INVENTORY + ".infrastructure..");

    @ArchTest
    static final ArchRule inventoryDomainDoesNotDependOnApplication = noClasses()
            .that().resideInAPackage(INVENTORY + ".domain..")
            .should().dependOnClassesThat().resideInAPackage(INVENTORY + ".application..");

    @ArchTest
    static final ArchRule orderServiceDoesNotDependOnInventory = noClasses()
            .that().haveFullyQualifiedName(ArchitectureTest.ROOT + ".service.OrderService")
            .should().dependOnClassesThat().resideInAPackage(INVENTORY + "..");
}

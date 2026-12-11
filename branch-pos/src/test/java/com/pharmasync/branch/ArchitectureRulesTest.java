package com.pharmasync.branch;

import com.pharmasync.domain.hardware.BarcodeScannerPort;
import com.pharmasync.domain.hardware.ReceiptPrinterPort;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(
        packages = {"com.pharmasync.domain", "com.pharmasync.branch"},
        importOptions = ImportOption.DoNotIncludeTests.class
)
public class ArchitectureRulesTest {

    @ArchTest
    static final ArchRule sharedDomainMustNotDependOnSpringOrJpa =
            noClasses()
                    .that().resideInAPackage("com.pharmasync.domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "jakarta.servlet.."
                    );

    @ArchTest
    static final ArchRule controllersMustNeverCallRepositoriesDirectly =
            noClasses()
                    .that().resideInAPackage("..controller..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("..repository..");

    @ArchTest
    static final ArchRule servicesMustNotDependOnControllers =
            noClasses()
                    .that().resideInAPackage("..service..")
                    .should().dependOnClassesThat()
                    .resideInAPackage("..controller..");

    @ArchTest
    static final ArchRule adaptersMustOnlyLiveInInfrastructureAdapter =
            classes()
                    .that().haveSimpleNameEndingWith("Adapter")
                    .or().implement(BarcodeScannerPort.class)
                    .or().implement(ReceiptPrinterPort.class)
                    .should().resideInAPackage("..infrastructure.adapter..");
}

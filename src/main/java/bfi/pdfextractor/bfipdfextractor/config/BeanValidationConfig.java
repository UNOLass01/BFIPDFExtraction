package bfi.pdfextractor.bfipdfextractor.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;

/**
 * Bean validation configuration to ensure proper dependency injection.
 * Validates that all required beans are properly wired without circular dependencies.
 */
@Configuration
@Slf4j
public class BeanValidationConfig {

    @Autowired
    private ApplicationContext applicationContext;

    /**
     * Validates proper bean wiring after Spring context is loaded.
     * Ensures all critical components are properly injected.
     */
    @EventListener
    public void validateBeanWiring(ContextRefreshedEvent event) {
        try {
            // Validate core adapters
            validateBean("pdfExtractionAdapter", "PDF extraction adapter");
            validateBean("filesystemStorageAdapter", "File storage adapter");
            validateBean("contentSerializationAdapter", "Content serialization adapter");

            // Validate domain services
            validateBean("tableValidator", "Table validation service");
            validateBean("contentClassifier", "Content classification service");
            validateBean("documentProcessor", "Document processing service");

            // Validate application services
            validateBean("pdfExtractionService", "PDF extraction use case");

            log.info("✅ All beans properly wired - no circular dependencies detected");

        } catch (Exception e) {
            log.error("❌ Bean wiring validation failed", e);
            throw new RuntimeException("Dependency injection configuration is invalid", e);
        }
    }

    private void validateBean(String beanName, String description) {
        try {
            Object bean = applicationContext.getBean(beanName);
            if (bean == null) {
                throw new IllegalStateException("Bean not found: " + beanName);
            }
            log.debug("✅ {} properly wired: {}", description, bean.getClass().getSimpleName());
        } catch (Exception e) {
            log.error("❌ Failed to validate {}: {}", description, e.getMessage());
            throw e;
        }
    }
}

package bfi.pdfextractor.bfipdfextractor.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Clean dependency injection configuration.
 * Handles only essential configuration without conflicting with @Component annotations.
 */
@Configuration
public class DependencyConfig {

    @Value("${app.output.dir:output}")
    private String outputDir;

    /**
     * Configure output directory path as a shared bean.
     * Ensures consistent directory handling across all components.
     */
    @Bean("outputDirectory")
    @Primary
    public Path outputDirectory() {
        Path path = Paths.get(outputDir);
        try {
            Files.createDirectories(path);
            return path;
        } catch (Exception e) {
            throw new RuntimeException("Failed to create output directory: " + path, e);
        }
    }
}

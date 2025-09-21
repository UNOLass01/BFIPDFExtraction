# PDF Extraction Microservice - Hexagonal Architecture

A microservice for extracting tables and text from PDF documents using hexagonal (ports and adapters) architecture.

## Current Architecture Status

### ✅ What's Working
- Basic hexagonal structure with ports and adapters
- Separation between application, domain, and infrastructure layers
- PDF processing logic preserved from original implementation
- Support for both numeric (tabular) and scanned (OCR) PDFs

### ❌ Current Problems and Architecture Issues

#### 1. **Weak Table Validation Logic**
**Problem**: The `isValidTableStructure()` method in `DocumentTableProcessor` is too permissive, causing text content to be incorrectly classified as tables.

**Current Issues**:
- Single lines of text are accepted as "tables" (1x1 structures)
- Headers without data rows pass validation
- Sparse content gets misclassified
- No content pattern analysis

**Impact**: Numeric PDFs return incorrect results with text treated as tables.

#### 2. **Mixed Responsibilities in Adapters**
**Problem**: Some adapters handle both infrastructure concerns and business logic.

**Issues**:
- `DocumentContentProcessor` mixes PDF extraction with file I/O
- `DocumentExtractionAdapter` has complex domain object mapping
- Serialization logic scattered across multiple classes

#### 3. **Incomplete Domain Model**
**Problem**: Domain objects don't fully represent business concepts.

**Issues**:
- `DocumentExtractionResult` has mixed concerns (raw bytes + domain objects)
- Missing clear boundaries between processed and raw content
- Domain validation logic mixed with infrastructure

#### 4. **Port Interfaces Not Domain-Focused**
**Problem**: Some ports leak implementation details.

**Issues**:
- File path handling in domain interfaces
- Storage concerns in application layer
- Media type handling in business logic

## Steps to Perfect Hexagonal Architecture

### Phase 1: Pure Domain Layer
```
1. Create rich domain models
   ├── Document (aggregate root)
   ├── Table (with validation rules)
   ├── TextBlock (with content analysis)
   └── ExtractionResult (business-focused)

2. Implement domain services
   ├── TableValidator (strengthened business rules)
   ├── ContentClassifier (business logic)
   └── DocumentProcessor (orchestration)
```

### Phase 2: Clean Application Layer
```
1. Define pure business ports
   ├── DocumentRepository (persistence abstraction)
   ├── ContentExtractor (extraction abstraction)
   └── ResultSerializer (output abstraction)

2. Implement use cases
   ├── ExtractDocumentContentUseCase
   ├── ClassifyDocumentUseCase
   └── ExportResultUseCase
```

### Phase 3: Infrastructure Adapters
```
1. Input adapters (driving)
   ├── REST controller (web interface)
   ├── CLI adapter (command line)
   └── Batch processor (scheduled jobs)

2. Output adapters (driven)
   ├── PDF extraction (Tabula/PDFBox wrapper)
   ├── File storage (local/cloud storage)
   └── Content serialization (CSV/TXT/JSON)
```

### Phase 4: Configuration & Assembly
```
1. Dependency injection configuration
2. Port-adapter wiring
3. Cross-cutting concerns (logging, monitoring)
4. Error handling strategy
```

## Recommended Fixes

### 1. Strengthen Table Validation
```java
// Current weak validation
public boolean isValidTableStructure(TableDto table) {
    return nonEmptyCells > 0; // Too weak!
}

// Recommended strong validation
public boolean isValidTableStructure(TableDto table) {
    return hasMinimumStructure(table) &&
           hasTabularPattern(table) &&
           hasConsistentLayout(table) &&
           hasBusinessValue(table);
}
```

### 2. Separate Domain from Infrastructure
```java
// Domain layer (business rules only)
public class Table {
    private final List<TableRow> rows;
    
    public boolean isValid() {
        return new TableValidator().validate(this);
    }
}

// Infrastructure layer (PDF extraction)
public class TabulaPdfExtractor implements ContentExtractor {
    public ExtractionResult extract(Document document) {
        // Tabula-specific implementation
    }
}
```

### 3. Clean Port Definitions
```java
// Business-focused port
public interface ContentExtractor {
    ExtractionResult extract(Document document);
}

// Not infrastructure-focused
public interface FileProcessor {
    Path processFile(Path input, Path output); // ❌ Leaks file system
}
```

### 4. Rich Domain Models
```java
public class Document {
    private final DocumentId id;
    private final DocumentType type;
    private final byte[] content;
    
    public boolean isTabular() {
        return type.equals(DocumentType.NUMERIC);
    }
    
    public ExtractionStrategy getStrategy() {
        return type.getExtractionStrategy();
    }
}
```

## Architecture Principles to Follow

### 1. **Dependency Rule**
- Dependencies point inward toward the domain
- Domain layer has no dependencies on infrastructure
- Application layer depends only on domain
- Infrastructure depends on application and domain

### 2. **Single Responsibility**
- Each class has one reason to change
- Separate business logic from technical concerns
- Clear boundaries between layers

### 3. **Interface Segregation**
- Small, focused port interfaces
- Clients don't depend on methods they don't use
- Role-based interface design

### 4. **Dependency Inversion**
- Depend on abstractions, not concretions
- High-level modules don't depend on low-level modules
- Both depend on abstractions

## Testing Strategy

### 1. **Domain Tests** (Unit)
```java
@Test
void shouldValidateTableStructure() {
    Table table = createTestTable();
    assertTrue(table.isValid());
}
```

### 2. **Application Tests** (Integration)
```java
@Test
void shouldExtractContentFromPdf() {
    // Test use case with mocked ports
}
```

### 3. **Adapter Tests** (Component)
```java
@Test
void shouldExtractTablesFromPdf() {
    // Test real PDF extraction
}
```

### 4. **End-to-End Tests**
```java
@Test
void shouldProcessPdfAndReturnCsv() {
    // Full system test
}
```

## Current Priority Fixes

1. **Immediate**: Strengthen `isValidTableStructure()` method
2. **Short-term**: Separate domain models from DTOs
3. **Medium-term**: Clean up port interfaces
4. **Long-term**: Complete hexagonal refactoring

## Technology Stack

- **Framework**: Spring Boot
- **PDF Processing**: Tabula, PDFBox
- **OCR**: Tesseract
- **Build**: Maven
- **Testing**: JUnit 5, Mockito
- **Documentation**: Swagger/OpenAPI

## Getting Started

1. Clone repository
2. Run `mvn spring-boot:run`
3. POST PDF to `/api/v1/pdf/extract`
4. Receive CSV (tables) or TXT (scanned) response

## Contributing

1. Follow hexagonal architecture principles
2. Write tests for all changes
3. Keep domain layer pure
4. Document architectural decisions

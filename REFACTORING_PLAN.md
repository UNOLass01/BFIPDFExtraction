# PDF Extraction Microservice - Hexagonal Architecture Refactoring Plan

## Current Codebase Analysis

### 🔍 Structural Problems Identified

#### 1. **Fragmented Port Structure**
Current scattered structure:
```
application/ports/out/pdf/          # PDF-specific ports
application/ports/out/serialization/ # Serialization ports  
application/ports/out/storage/       # Storage ports
application/ports/out/dto/           # DTOs mixed with ports
application/ports/in/dto/            # More DTOs in wrong place
```

#### 2. **Duplicate Classes Creating Conflicts**
- `ExtractionResult` vs `ExtractionResultDto`
- `ContentSerializer` vs `ContentSerializationAdapter`
- `DocumentExtractor` (interface) vs `DocumentExtractionAdapter` (deleted) vs `PdfExtractionAdapter`

#### 3. **Domain Model with Mixed Concerns**
`DocumentExtractionResult` has two conflicting constructors:
- Business constructor: `(List<PagedTextBlock>, List<PagedTable>, String, int)`
- Infrastructure constructor: `(..., byte[] rawContent, String filename)`

#### 4. **Over-Complex Adapters**
`DocumentContentProcessor` does everything:
- PDF extraction (200+ lines)
- File I/O operations
- Storage coordination
- Content formatting
- Table processing

## 📋 Phase-by-Phase Refactoring Plan

### Phase 1: Clean Package Structure (Day 1)

#### Step 1.1: Reorganize Port Packages (2 hours)
**Goal**: Move all ports to clean hexagonal structure

**Actions**:
1. **Create new clean port structure**:
   ```bash
   application/ports/in/     # Use case interfaces only
   application/ports/out/    # Infrastructure abstractions only
   ```

2. **Move files to correct locations**:
   ```bash
   # Input Ports (Use Cases)
   Move: application/ports/in/PdfExtractionUseCase.java → Keep
   Delete: application/ports/in/dto/ExtractionResultDto.java (duplicate)
   
   # Output Ports (Infrastructure Abstractions)  
   Move: application/ports/out/pdf/* → application/ports/out/
   Move: application/ports/out/serialization/* → application/ports/out/
   Move: application/ports/out/storage/* → application/ports/out/
   ```

3. **Clean up DTOs**:
   ```bash
   Move: application/ports/out/dto/* → domain/model/dto/
   # DTOs should be in domain, not mixed with ports
   ```

#### Step 1.2: Remove Duplicate Classes (1 hour)
**Actions**:
1. **Delete `ExtractionResultDto`** - keep only `ExtractionResult`
2. **Consolidate serialization classes** - keep only one implementation
3. **Fix `DocumentExtractor` conflicts** - ensure single implementation

#### Step 1.3: Fix Import Statements (1 hour)
**Actions**:
1. Update all import statements to new package structure
2. Fix dependency injection configuration
3. Verify compilation

### Phase 2: Simplify Domain (Day 2)

#### Step 2.1: Create Pure Domain Models (3 hours)
**Goal**: Remove infrastructure concerns from domain

**Actions**:
1. **Create simple DocumentExtractionResult**:
   ```java
   public final class DocumentExtractionResult {
       private final DocumentType type;
       private final List<ContentBlock> content;
       private final int pageCount;
       // NO raw bytes, NO filenames
   }
   ```

2. **Create proper Value Objects**:
   ```java
   public enum DocumentType { NUMERIC, SCANNED }
   public class ContentBlock { /* text or table data */ }
   public class DocumentId { /* unique identifier */ }
   ```

3. **Move infrastructure data to separate layer**:
   ```java
   public class ExtractionResult {
       private final byte[] data;
       private final String filename;
       private final MediaType mediaType;
       // Infrastructure concerns only
   }
   ```

#### Step 2.2: Create Domain Services (2 hours)
**Actions**:
1. **TableValidator** - move validation logic from adapters
2. **ContentClassifier** - move classification logic to domain
3. **DocumentProcessor** - orchestrate domain operations

#### Step 2.3: Clean Domain Dependencies (1 hour)
**Actions**:
1. Remove all infrastructure imports from domain
2. Ensure domain depends only on itself
3. Create clean domain interfaces

### Phase 3: Focused Adapters (Days 3-4)

#### Step 3.1: Split DocumentContentProcessor (4 hours)
**Goal**: Create single-purpose adapters

**Current monolithic class** → **Focused adapters**:

1. **PdfExtractionAdapter**:
   ```java
   @Component
   public class PdfExtractionAdapter implements ContentExtractor {
       // Only PDF processing using existing PDFProcessor
       // NO file I/O, NO storage operations
   }
   ```

2. **FileStorageAdapter**:
   ```java
   @Component  
   public class FileStorageAdapter implements StoragePort {
       // Only file system operations
       // NO business logic
   }
   ```

3. **ContentSerializationAdapter**:
   ```java
   @Component
   public class ContentSerializationAdapter implements ContentSerializer {
       // Only content serialization
       // NO PDF processing, NO file operations
   }
   ```

#### Step 3.2: Create Clean Adapter Interfaces (2 hours)
**Actions**:
1. **ContentExtractor** - business-focused extraction
2. **StoragePort** - infrastructure storage abstraction  
3. **ContentSerializer** - output formatting abstraction

#### Step 3.3: Implement Proper Dependency Injection (2 hours)
**Actions**:
1. Configure Spring beans properly
2. Remove circular dependencies
3. Ensure single responsibility per bean

### Phase 4: Testing & Validation (Day 5)

#### Step 4.1: Domain Unit Tests (2 hours)
**Actions**:
1. Test `DocumentExtractionResult` creation
2. Test `TableValidator` logic
3. Test `ContentClassifier` business rules
4. Test domain services in isolation

#### Step 4.2: Adapter Integration Tests (3 hours)
**Actions**:
1. Test `PdfExtractionAdapter` with real PDFs
2. Test `FileStorageAdapter` with file system
3. Test `ContentSerializationAdapter` output
4. Mock external dependencies

#### Step 4.3: End-to-End API Tests (1 hour)
**Actions**:
1. Test complete PDF extraction flow
2. Test error handling scenarios
3. Verify response formats
4. Performance validation

## 🎯 Detailed Implementation Steps

### Phase 1 Detailed Steps

#### Step 1.1.1: Create New Port Structure
```bash
# Create directories
mkdir -p src/main/java/bfi/pdfextractor/bfipdfextractor/application/ports/in
mkdir -p src/main/java/bfi/pdfextractor/bfipdfextractor/application/ports/out
mkdir -p src/main/java/bfi/pdfextractor/bfipdfextractor/domain/model/dto
```

#### Step 1.1.2: Move Input Ports
```bash
# Keep PdfExtractionUseCase in application/ports/in/
# Delete ExtractionResultDto (duplicate)
# Keep ExtractionResult in application/ports/in/
```

#### Step 1.1.3: Move Output Ports
```bash
# Move all interfaces to application/ports/out/:
- ContentSerializer
- DocumentClassifier  
- DocumentExtractor
- ImageRenderer
- StoragePort
- TableProcessor
- TableWriter
- TextExtractor
```

#### Step 1.1.4: Move DTOs to Domain
```bash
# Move to domain/model/dto/:
- TableCellDto
- TableDto  
- TextBlockDto
```

### Phase 2 Detailed Steps

#### Step 2.1.1: Create Pure DocumentExtractionResult
```java
package bfi.pdfextractor.bfipdfextractor.domain.model;

public final class DocumentExtractionResult {
    private final DocumentType type;
    private final List<ContentBlock> content;
    private final int pageCount;
    private final ProcessingMetadata metadata;
    
    // Single constructor - no infrastructure concerns
    public DocumentExtractionResult(DocumentType type, 
                                   List<ContentBlock> content, 
                                   int pageCount,
                                   ProcessingMetadata metadata) {
        this.type = type;
        this.content = content;
        this.pageCount = pageCount;
        this.metadata = metadata;
    }
    
    // Business methods only
    public boolean hasTabularContent() {
        return type == DocumentType.NUMERIC;
    }
    
    public boolean isValidExtraction() {
        return !content.isEmpty() && pageCount > 0;
    }
}
```

#### Step 2.1.2: Create Value Objects
```java
public enum DocumentType { 
    NUMERIC("Tabular data with structured tables"),
    SCANNED("Text content from OCR processing");
}

public abstract class ContentBlock {
    public static class TextContent extends ContentBlock { /* ... */ }
    public static class TableContent extends ContentBlock { /* ... */ }
}

public class ProcessingMetadata {
    private final Instant processedAt;
    private final Duration processingTime;
    private final String algorithm;
}
```

### Phase 3 Detailed Steps

#### Step 3.1.1: Create PdfExtractionAdapter
```java
@Component
@RequiredArgsConstructor
public class PdfExtractionAdapter implements ContentExtractor {
    private final PDFProcessor pdfProcessor; // Existing logic
    
    @Override
    public DocumentExtractionResult extract(Document document) {
        // Use existing PDFProcessor.execute()
        // Convert result to domain model
        // NO file I/O concerns
    }
}
```

#### Step 3.1.2: Create FileStorageAdapter  
```java
@Component
public class FileStorageAdapter implements StoragePort {
    @Override
    public void save(String path, byte[] content) {
        // Pure file system operations
    }
    
    @Override  
    public byte[] load(String path) {
        // Pure file system operations
    }
}
```

## 📊 Success Metrics

### Before Refactoring
- **47 Java files** with mixed responsibilities
- **4+ duplicate classes** causing conflicts
- **3 package levels** for ports (fragmented)
- **200+ lines** in monolithic DocumentContentProcessor
- **Mixed domain/infrastructure** concerns

### After Refactoring  
- **~35 Java files** with single responsibilities
- **0 duplicate classes** - clean structure
- **2 package levels** for ports (clean)
- **<50 lines** per focused adapter
- **Pure domain layer** - no infrastructure

### Expected Benefits
- ✅ **50% less complexity** - focused classes
- ✅ **Clear separation** - proper boundaries  
- ✅ **Easy testing** - isolated components
- ✅ **True hexagonal architecture** - dependency rule followed
- ✅ **No runtime conflicts** - single implementations

## 🚨 Risk Mitigation

### Preserve PDF Processing Logic
- **Never modify** existing `PDFProcessor.execute()` method
- **Never change** table validation business logic
- **Never alter** OCR processing workflow
- **Only change** architectural boundaries and wiring

### Incremental Approach
- **Phase by phase** - validate each step
- **Backward compatibility** - keep APIs working
- **Gradual migration** - minimal disruption
- **Testing at each phase** - ensure functionality

### Rollback Plan
- **Git branches** for each phase
- **Checkpoint commits** before major changes
- **Automated tests** to verify functionality
- **Documentation** of changes made

## 🏁 Final Architecture

After completion, the structure will be:

```
domain/
├── model/          # Pure business objects
├── service/        # Domain services  
└── dto/           # Data transfer objects

application/
├── ports/in/      # Use case interfaces
├── ports/out/     # Infrastructure abstractions
└── service/       # Application orchestration

adapters/
├── in/web/        # REST controllers
└── out/           # Infrastructure implementations
    ├── pdf/       # PDF processing
    ├── storage/   # File operations  
    └── serialization/ # Content formatting
```

This plan will transform your functional but architecturally flawed codebase into a clean, maintainable hexagonal microservice while preserving all your PDF processing logic.

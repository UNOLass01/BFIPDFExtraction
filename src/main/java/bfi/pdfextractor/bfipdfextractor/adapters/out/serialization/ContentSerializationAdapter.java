package bfi.pdfextractor.bfipdfextractor.adapters.out.serialization;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.ContentSerializer;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.domain.model.ContentBlock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Content serializer that works with clean domain model.
 * Converts domain objects to infrastructure output formats.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ContentSerializationAdapter implements ContentSerializer {

    @Override
    public byte[] serializeToCsv(DocumentExtractionResult result) {
        // For NUMERIC PDFs, extract content from domain objects
        if (result.hasTabularContent()) {
            return extractContentAsBytes(result);
        }
        return new byte[0];
    }

    @Override
    public byte[] serializeToText(DocumentExtractionResult result) {
        // For SCANNED PDFs, extract content from domain objects
        if (result.hasTextContent()) {
            return extractContentAsBytes(result);
        }
        return new byte[0];
    }

    @Override
    public String getFilename(DocumentExtractionResult result, String originalFilename) {
        // Generate filename based on domain result
        String baseName = originalFilename != null ?
            originalFilename.replaceFirst("\\.[^.]+$", "") : "extracted";

        if (result.hasTabularContent()) {
            return baseName + "_tables.csv";
        } else {
            return baseName + "_text.txt";
        }
    }

    @Override
    public String getMediaType(DocumentExtractionResult result) {
        if (result.hasTabularContent()) {
            return "text/csv";
        } else {
            return "text/plain";
        }
    }

    private byte[] extractContentAsBytes(DocumentExtractionResult result) {
        StringBuilder content = new StringBuilder();

        for (ContentBlock block : result.getContent()) {
            content.append(block.getContent());
            if (block.getType() == ContentBlock.ContentType.TABLE) {
                content.append("\n");
            }
        }

        return content.toString().getBytes(StandardCharsets.UTF_8);
    }
}

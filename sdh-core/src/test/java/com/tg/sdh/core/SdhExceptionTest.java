package com.tg.sdh.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tg.sdh.core.spi.SourceRow;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SdhExceptionTest {

    @Test
    void schemaNotFoundCarriesCode() {
        var ex = new SchemaNotFoundException("t1", "CRM", "crm-customer", "1.0.0");
        assertThat(ex.getErrorCode()).isEqualTo(SdhErrorCode.SCHEMA_NOT_FOUND);
        assertThat(ex.getMessage()).contains("crm-customer").contains("1.0.0");
    }

    @Test
    void schemaImmutableCarriesCode() {
        var ex = new SchemaImmutableException("crm-customer", "1.0.0");
        assertThat(ex.getErrorCode()).isEqualTo(SdhErrorCode.SCHEMA_IMMUTABLE);
    }

    @Test
    void mappingInvalidCarriesCode() {
        var ex = new MappingInvalidException("missing source field");
        assertThat(ex.getErrorCode()).isEqualTo(SdhErrorCode.MAPPING_INVALID);
    }

    @Test
    void transformFailedCarriesCodeAndCause() {
        var cause = new RuntimeException("divide by zero");
        var ex = new TransformFailedException("DATE_FORMAT", cause);
        assertThat(ex.getErrorCode()).isEqualTo(SdhErrorCode.TRANSFORM_FAILED);
        assertThat(ex.getCause()).isSameAs(cause);
        assertThat(ex.getMessage()).contains("DATE_FORMAT");
    }

    @Test
    void validationFailedExposesFieldErrors() {
        var errors = List.of(
                new ValidationFailedException.FieldError("/payload/phone", "must match pattern"),
                new ValidationFailedException.FieldError("/payload/name", "must not be empty"));
        var ex = new ValidationFailedException(errors);
        assertThat(ex.getErrorCode()).isEqualTo(SdhErrorCode.VALIDATION_FAILED);
        assertThat(ex.fieldErrors()).hasSize(2);
        assertThat(ex.fieldErrors().get(0).fieldPath()).isEqualTo("/payload/phone");
    }

    @Test
    void validationFailedFieldErrorsAreImmutable() {
        var ex = new ValidationFailedException(List.of(new ValidationFailedException.FieldError("/payload/x", "bad")));
        assertThatThrownBy(() -> ex.fieldErrors().add(null)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void sourceRowNullFieldsBecomesEmpty() {
        var row = new SourceRow(1, null);
        assertThat(row.fields()).isEmpty();
    }

    @Test
    void sourceRowFieldsAreImmutable() {
        var row = new SourceRow(2, Map.of("k", "v"));
        assertThatThrownBy(() -> row.fields().put("x", "y")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void sourceRowRejectsZeroRowNumber() {
        assertThatThrownBy(() -> new SourceRow(0, Map.of())).isInstanceOf(IllegalArgumentException.class);
    }
}

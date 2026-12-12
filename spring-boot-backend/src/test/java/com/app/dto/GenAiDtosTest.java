package com.app.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.app.dto.GenAiDtos.TaskContextDto;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

class GenAiDtosTest {
    @Test
    void taskContextDueDateIsSerializedAsAnIsoString() throws Exception {
        JsonMapper mapper = JsonMapper.builder()
                .addModule(new JavaTimeModule())
                .enable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .build();
        TaskContextDto task = new TaskContextDto(
                "task-id",
                "Prepare report",
                null,
                "TODO",
                "HIGH",
                "2026-12-11",
                null,
                null);

        String dueDate = mapper.readTree(mapper.writeValueAsString(task))
                .path("dueDate")
                .asText();

        assertEquals("2026-12-11", dueDate);
    }
}

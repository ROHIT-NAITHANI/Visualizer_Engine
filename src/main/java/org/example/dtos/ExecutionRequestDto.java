package org.example.dtos;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

public record ExecutionRequestDto(
        String code,
        String methodName,
        List<ParamDto> params,
        JsonNode input

) {
}

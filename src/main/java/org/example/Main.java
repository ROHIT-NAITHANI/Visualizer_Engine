package org.example;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.dtos.ExecutionRequestDto;

public class Main {
     public static void main(String[] args) throws Exception {
          ObjectMapper mapper = new ObjectMapper();

          // Read JSON from stdin
          ExecutionRequestDto requestDto = mapper.readValue(System.in, ExecutionRequestDto.class);

          System.err.println("Method: " + requestDto.methodName());
          System.err.println("Code: " + requestDto.code());
          System.err.println("Test Input: " + requestDto.input());

     }
}
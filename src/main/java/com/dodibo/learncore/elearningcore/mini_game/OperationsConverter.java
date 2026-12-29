package com.dodibo.learncore.elearningcore.mini_game;

import com.dodibo.learncore.elearningcore.mini_game.enums.Operation;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** Stores the operations in one column: "ADDITION,DIVISION". A separate table would be too much for four values. */
@Converter
public class OperationsConverter implements AttributeConverter<List<Operation>, String> {

    @Override
    public String convertToDatabaseColumn(List<Operation> operations) {
        return operations == null ? null : operations.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    @Override
    public List<Operation> convertToEntityAttribute(String column) {
        return column == null ? null : Arrays.stream(column.split(",")).map(Operation::valueOf).toList();
    }
}

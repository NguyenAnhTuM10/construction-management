package com.example.construction_management.support;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/** Một response HTTP đã đọc hết thân. */
public record Reply(int status, String body) {

    private static final JsonMapper JSON = new JsonMapper();

    public JsonNode json() {
        try {
            return JSON.readTree(body);
        } catch (JacksonException e) {
            throw new AssertionError("Thân response không phải JSON (status " + status + "): " + body, e);
        }
    }

    public JsonNode data() {
        return json().path("data");
    }

    public boolean is2xx() {
        return status / 100 == 2;
    }

    public static List<String> keys(JsonNode object) {
        return new ArrayList<>(object.propertyNames());
    }

    @Override
    public String toString() {
        return status + " " + body;
    }
}

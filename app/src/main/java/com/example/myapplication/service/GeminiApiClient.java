package com.example.myapplication.service;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GeminiApiClient {
    private static final String API_KEY = "AIzaSyBRKHENu1Ou4pHyUUm9MkvJxGk7qym2EII";
    private static final String API_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent?key=" + API_KEY;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    public interface GeminiCallback {
        void onSuccess(String response);
        void onError(Throwable throwable);
    }

    public void generateContent(String prompt, GeminiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = URI.create(API_URL).toURL();
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("x-goog-api-key", API_KEY); // Dual Auth: URL + Header
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(30000);
                conn.setDoOutput(true);

                // Build request body
                JSONObject requestBody = new JSONObject();
                JSONArray contents = new JSONArray();
                JSONObject contentObj = new JSONObject();
                JSONArray parts = new JSONArray();
                JSONObject partObj = new JSONObject();
                partObj.put("text", prompt);
                parts.put(partObj);
                contentObj.put("parts", parts);
                contents.put(contentObj);
                requestBody.put("contents", contents);

                Log.d("GeminiAPI", "Calling: " + API_URL);

                OutputStream os = conn.getOutputStream();
                os.write(requestBody.toString().getBytes());
                os.flush();
                os.close();

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String inputLine;
                    while ((inputLine = in.readLine()) != null) {
                        response.append(inputLine);
                    }
                    in.close();

                    String resultText = parseGeminiResponse(response.toString());
                    handler.post(() -> callback.onSuccess(resultText));
                } else {
                    StringBuilder errorResponse = new StringBuilder();
                    try (BufferedReader errorReader = new BufferedReader(new InputStreamReader(conn.getErrorStream()))) {
                        String errorLine;
                        while ((errorLine = errorReader.readLine()) != null) {
                            errorResponse.append(errorLine);
                        }
                    } catch (Exception ignored) {}
                    
                    String errorMsg = "HTTP Error: " + responseCode + " - " + errorResponse.toString();
                    android.util.Log.e("GeminiAPI", errorMsg);
                    
                    if (responseCode == 404) {
                        listAvailableModels(); // Diagnostic call
                    }
                    
                    handler.post(() -> callback.onError(new Exception(errorMsg)));
                }

            } catch (Exception e) {
                android.util.Log.e("GeminiAPI", "Connection failed", e);
                handler.post(() -> callback.onError(e));
            }
        });
    }

    private void listAvailableModels() {
        executor.execute(() -> {
            try {
                URL url = URI.create("https://generativelanguage.googleapis.com/v1beta/models?key=" + API_KEY).toURL();
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                int code = conn.getResponseCode();
                Log.d("GeminiAPI", "ListModels Response Code: " + code);
                if (code == 200) {
                    BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    String line;
                    while ((line = in.readLine()) != null) {
                        Log.d("GeminiAPI", "Available Model: " + line);
                    }
                    in.close();
                }
            } catch (Exception e) {
                Log.e("GeminiAPI", "Failed to list models", e);
            }
        });
    }

    private String parseGeminiResponse(String jsonResponse) {
        try {
            JSONObject root = new JSONObject(jsonResponse);
            JSONArray candidates = root.getJSONArray("candidates");
            if (candidates.length() > 0) {
                JSONObject firstCandidate = candidates.getJSONObject(0);
                JSONObject content = firstCandidate.getJSONObject("content");
                JSONArray parts = content.getJSONArray("parts");
                if (parts.length() > 0) {
                    return parts.getJSONObject(0).getString("text");
                }
            }
        } catch (Exception e) {
            Log.e("GeminiApiClient", "Error parsing response", e);
        }
        return "";
    }
}

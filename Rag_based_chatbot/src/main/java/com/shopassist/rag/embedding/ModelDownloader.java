package com.shopassist.rag.embedding;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Downloads the lecture ONNX file the first time the app starts, then reuses
 * the copy under models/. After that, embeddings run with no network.
 */
public final class ModelDownloader {

    private static final int MAX_REDIRECTS = 5;
    private static final long MIN_BYTES = 1_000_000L;

    private ModelDownloader() {
    }

    public static void ensure(File destination, String url) throws IOException {
        if (destination.isFile() && destination.length() >= MIN_BYTES) {
            return;
        }
        File parent = destination.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Could not create " + parent.getAbsolutePath());
        }
        File temporary = new File(destination.getAbsolutePath() + ".download");
        try {
            download(url, temporary);
            if (temporary.length() < MIN_BYTES) {
                throw new IOException("Downloaded model is too small (" + temporary.length() + " bytes).");
            }
            if (destination.exists() && !destination.delete()) {
                throw new IOException("Could not replace " + destination.getAbsolutePath());
            }
            if (!temporary.renameTo(destination)) {
                throw new IOException("Could not move the model into " + destination.getAbsolutePath());
            }
        } finally {
            if (temporary.exists() && !temporary.delete()) {
                temporary.deleteOnExit();
            }
        }
    }

    private static void download(String urlString, File destination) throws IOException {
        URL url = new URL(urlString);
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(120000);
            connection.setRequestProperty("User-Agent", "rag-based-chatbot");
            int status = connection.getResponseCode();
            if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                String location = connection.getHeaderField("Location");
                connection.disconnect();
                if (location == null) {
                    throw new IOException("Model download redirected without a Location header.");
                }
                url = new URL(url, location);
                continue;
            }
            if (status != 200) {
                connection.disconnect();
                throw new IOException("Model download failed with HTTP " + status + " from " + url);
            }
            InputStream input = connection.getInputStream();
            FileOutputStream output = new FileOutputStream(destination);
            try {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
            } finally {
                try {
                    output.close();
                } finally {
                    input.close();
                    connection.disconnect();
                }
            }
            return;
        }
        throw new IOException("Model download followed too many redirects.");
    }
}

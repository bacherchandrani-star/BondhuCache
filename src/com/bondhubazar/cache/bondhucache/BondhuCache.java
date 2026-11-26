
package com.bondhubazar.cache.bondhucache;

// App Inventor প্রয়োজনীয় Import
import com.google.appinventor.components.annotations.Extension;
import com.google.appinventor.components.annotations.SimpleFunction;
import com.google.appinventor.components.runtime.AndroidNonvisibleComponent;
import com.google.appinventor.components.runtime.ComponentContainer;

// Android প্রয়োজনীয় Import
import android.content.Context;
import android.util.Base64;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.IOException;

import java.nio.charset.StandardCharsets;

@Extension(
    description = "Bondhu Bazar Cache Management Extension V1"
)
public class BondhuCache extends AndroidNonvisibleComponent {

    // Android Context
    private Context context;

    // Cache-এর জন্য আলাদা Folder
    private File cacheFolder;

    // Constructor
    public BondhuCache(ComponentContainer container) {
        super(container.$form());

        context = container.$context();

        // App-এর নিজস্ব Cache Folder তৈরি
        cacheFolder = new File(
            context.getCacheDir(),
            "BondhuBazarCache"
        );

        if (!cacheFolder.exists()) {
            cacheFolder.mkdirs();
        }
    }

    // Key-কে নিরাপদ File Name-এ পরিবর্তন
    private String makeFileName(String key) {
        return Base64.encodeToString(
            key.getBytes(StandardCharsets.UTF_8),
            Base64.URL_SAFE |
            Base64.NO_WRAP |
            Base64.NO_PADDING
        );
    }

    // Cache File তৈরি
    private File getCacheFile(String key) {
        return new File(cacheFolder, makeFileName(key) + ".cache");
    }

    // Expiry File তৈরি
    private File getExpiryFile(String key) {
        return new File(cacheFolder, makeFileName(key) + ".expiry");
    }

    // Cache Save করা
    @SimpleFunction(description = "Save data into Cache")
    public boolean SaveCache(String key, String data) {

        if (key == null || key.isEmpty() || data == null) {
            return false;
        }

        try {
            File file = getCacheFile(key);

            FileOutputStream output = new FileOutputStream(file);

            output.write(
                data.getBytes(StandardCharsets.UTF_8)
            );

            output.close();

            // নতুন ডেটা Save করলে পুরোনো Expiry সরানো
            File expiry = getExpiryFile(key);
            if (expiry.exists()) {
                expiry.delete();
            }

            return true;

        } catch (Exception e) {
            return false;
        }
    }

    // Cache থেকে Data নেওয়া
    @SimpleFunction(description = "Get data from Cache")
    public String GetCache(String key) {

        if (key == null || key.isEmpty()) {
            return "";
        }

        if (!IsCacheAvailable(key)) {
            return "";
        }

        try {
            File file = getCacheFile(key);

            FileInputStream input = new FileInputStream(file);

            byte[] bytes = new byte[(int) file.length()];

            int count = input.read(bytes);

            input.close();

            if (count < 0) {
                return "";
            }

            return new String(
                bytes,
                0,
                count,
                StandardCharsets.UTF_8
            );

        } catch (Exception e) {
            return "";
        }
    }

    // নির্দিষ্ট Cache মুছে ফেলা
    @SimpleFunction(description = "Remove specific Cache")
    public boolean RemoveCache(String key) {

        if (key == null || key.isEmpty()) {
            return false;
        }

        File file = getCacheFile(key);
        File expiry = getExpiryFile(key);

        boolean result = true;

        if (file.exists() && !file.delete()) {
            result = false;
        }

        if (expiry.exists() && !expiry.delete()) {
            result = false;
        }

        return result;
    }

    // সব Cache মুছে ফেলা
    @SimpleFunction(description = "Clear all Bondhu Cache")
    public void ClearAllCache() {

        if (!cacheFolder.exists()) {
            return;
        }

        File[] files = cacheFolder.listFiles();

        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
    }

    // Cache-এর মোট Size KB-তে দেখা
    @SimpleFunction(description = "Get total Cache size in KB")
    public int GetCacheSize() {

        long totalSize = 0;

        if (!cacheFolder.exists()) {
            return 0;
        }

        File[] files = cacheFolder.listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.isFile()) {
                    totalSize += file.length();
                }
            }
        }

        return (int) (totalSize / 1024);
    }

    // Cache-এর Expiry নির্ধারণ
    // expiryMinutes = 0 হলে Expiry থাকবে না
    @SimpleFunction(description = "Set Cache expiry in minutes")
    public boolean SetCacheExpiry(
        String key,
        int expiryMinutes
    ) {

        if (key == null || key.isEmpty() || expiryMinutes < 0) {
            return false;
        }

        File cache = getCacheFile(key);

        if (!cache.exists()) {
            return false;
        }

        File expiry = getExpiryFile(key);

        try {
            long expiryTime = 0;

            if (expiryMinutes > 0) {
                expiryTime = System.currentTimeMillis()
                    + (long) expiryMinutes * 60 * 1000;
            }

            FileOutputStream output = new FileOutputStream(expiry);

            output.write(
                String.valueOf(expiryTime)
                    .getBytes(StandardCharsets.UTF_8)
            );

            output.close();

            return true;

        } catch (Exception e) {
            return false;
        }
    }

    // Cache আছে কি না এবং Expiry শেষ হয়েছে কি না পরীক্ষা
    @SimpleFunction(description = "Check whether Cache is available")
    public boolean IsCacheAvailable(String key) {

        if (key == null || key.isEmpty()) {
            return false;
        }

        File cache = getCacheFile(key);

        if (!cache.exists()) {
            return false;
        }

        File expiry = getExpiryFile(key);

        if (expiry.exists()) {
            try {
                FileInputStream input = new FileInputStream(expiry);

                byte[] bytes = new byte[(int) expiry.length()];

                int count = input.read(bytes);

                input.close();

                if (count <= 0) {
                    RemoveCache(key);
                    return false;
                }

                long expiryTime = Long.parseLong(
                    new String(bytes, 0, count, StandardCharsets.UTF_8)
                );

                // সময় 0 হলে Cache-এর মেয়াদ শেষ হবে না
                if (expiryTime > 0 &&
                    System.currentTimeMillis() >= expiryTime) {

                    RemoveCache(key);
                    return false;
                }

            } catch (Exception e) {
                RemoveCache(key);
                return false;
            }
        }

        return true;
    }
}

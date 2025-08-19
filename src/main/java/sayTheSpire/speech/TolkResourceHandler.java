package sayTheSpire.speech;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Vector;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import sayTheSpire.Output;

public class TolkResourceHandler extends TolkHandler {

    private static Logger logger = LogManager.getLogger(TolkResourceHandler.class.getName());

    public TolkResourceHandler() {
        super();
        this.setName("tolk_resources");
    }

    /**
     * Disposes of the DLL resources.
     * 
     * This method is called when the game is closed.
     */
    public void disposeResources() {
        logger.info("Disposing DLL resources.");
        String resources[] = getResources();
        String gameDir = System.getProperty("user.dir");
        try {
            for (String resource : resources) {
                String filePath = gameDir + "/" + resource;
                logger.debug("delete file: " + filePath);
                File file = new File(filePath);
                file.delete();
            }
        } catch (Exception e) {
            logger.error(e.getMessage());
            e.printStackTrace();
        }
        logger.info("All files cleared.");
    }

    /**
     * Copy the required DLL from mods directory to the game directory.
     * 
     * @return True if the resources were successfully copied, false otherwise.
     */
    public Boolean loadResources() {
        try {
            String gameDir = System.getProperty("user.dir");
            String modDLLPath = gameDir + "/mods/" + getPath();
            String path = getPath();
            String resources[] = getResources();

            // Check if the mods directory exists, and create it if it doesn't.
            File modDir = new File(modDLLPath);
            if (!modDir.exists()) {
                logger.info("Mods directory does not exist, creating: " + modDLLPath);
                if (!modDir.mkdirs()) {
                    logger.error("Failed to create mods directory: " + modDLLPath);
                    return false;
                }
                logger.info("Successfully created mods directory: " + modDLLPath);
            }

            for (String resource : resources) {
                // 从 mods 目录复制文件到游戏根目录
                File sourceFile = new File(modDLLPath + resource);
                File targetFile = new File(gameDir + "/" + resource);

                if (!sourceFile.exists()) {
                    logger.warn("Source file does not exist: " + sourceFile.getAbsolutePath());
                    continue;
                }

                // 使用 Files.copy 进行文件复制
                try (InputStream inputStream = new java.io.FileInputStream(sourceFile);
                        FileOutputStream outputStream = new FileOutputStream(targetFile)) {

                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = inputStream.read(buffer)) != -1) {
                        outputStream.write(buffer, 0, len);
                    }

                    logger.info("Successfully copied: from " + sourceFile.getAbsolutePath() + " to "
                            + targetFile.getAbsolutePath());
                }
            }
        } catch (Exception e) {
            logger.error("Error copying files from mods directory: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
        logger.info("All files copied from mods directory");
        return true;
    }

    public void unload() {
        super.unload();
        try {
            if (Output.config.getBoolean("resources.unload_native_libs")) {
                logger.info("attempting to unload native libs");
                unloadNativeLibs();
                logger.info("Native libs successfully unloaded.");
            }
        } catch (Throwable t) {
            logger.error(t.getMessage());
            t.printStackTrace();
        }
        logger.info("Tolk successfully unloaded.");
    }

    public static String getPath() {
        String path = "/tolk/";
        if (!is64Bit()) {
            path += "x86";
        } else {
            path += "x64";
        }
        path += "/";
        return path;
    }

    public static String[] getResources() {
        if (!is64Bit()) {
            return new String[] { "Tolk.dll", "nvdaControllerClient32.dll", "SAAPI32.dll", "BoyCtrl.dll", "ZDSRAPI.dll",
                    "ZDSRAPI.ini" };
        } else {
            return new String[] { "Tolk.dll", "nvdaControllerClient64.dll", "SAAPI64.dll", "BoyCtrl-x64.dll",
                    "ZDSRAPI_x64.dll", "ZDSRAPI.ini" };
        }
    }

    public static Boolean is64Bit() {
        if (System.getProperty("os.name").contains("Windows")) {
            return System.getenv("ProgramFiles(x86)") != null;
        } else {
            return System.getProperty("os.arch").indexOf("64") != -1;
        }
    }

    public void unloadNativeLibs() throws Throwable {
        // Unfortunately this horrifying abomination is required in order to remove dll files after
        // unloading
        ClassLoader classLoader = this.getClass().getClassLoader();
        Field field = ClassLoader.class.getDeclaredField("nativeLibraries");
        field.setAccessible(true);
        Vector libs = (Vector) field.get(classLoader);
        for (Object o : libs) {
            Method finalize = o.getClass().getDeclaredMethod("finalize", new Class[0]);
            finalize.setAccessible(true);
            finalize.invoke(o, new Object[0]);
        }
    }
}

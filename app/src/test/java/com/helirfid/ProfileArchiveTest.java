package com.helirfid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** ProfileArchive（整庫 zip 匯出／匯入）單元測試 */
public class ProfileArchiveTest {

    private static File tempDir() throws Exception {
        return Files.createTempDirectory("cc-archive").toFile();
    }

    private static CardProfile makeProfile(String uid, int sectorCount, int blockCount, String key) {
        CardProfile p = new CardProfile(uid, sectorCount, blockCount);
        p.putKey(0, key, null);
        byte[] dump = new byte[blockCount * 16];
        for (int i = 0; i < dump.length; i++) dump[i] = (byte) (i + uid.hashCode());
        p.putDump(dump);
        return p;
    }

    @Test
    public void exportImportRoundTrip() throws Exception {
        File src = tempDir();
        ProfileStore s1 = new ProfileStore(src);
        assertTrue(s1.save(makeProfile("A0B1C2D3", 16, 64, "FFFFFFFFFFFF")));
        assertTrue(s1.save(makeProfile("11223344", 16, 64, "A0A1A2A3A4A5")));

        byte[] zip = ProfileArchive.exportZip(src);
        assertTrue(zip.length > 0);

        File dst = tempDir();
        ProfileStore s2 = new ProfileStore(dst);
        int n = ProfileArchive.importZip(dst, zip);
        assertEquals(2, n);
        assertEquals(2, s2.count());

        CardProfile a = s2.load("A0B1C2D3");
        assertNotNull(a);
        assertEquals("FFFFFFFFFFFF", a.keyA[0]);
        assertArrayEquals(s1.load("A0B1C2D3").dump, a.dump);

        CardProfile b = s2.load("11223344");
        assertNotNull(b);
        assertEquals("A0A1A2A3A4A5", b.keyA[0]);
        assertArrayEquals(s1.load("11223344").dump, b.dump);
    }

    @Test
    public void zipContainsMfdFiles() throws Exception {
        File src = tempDir();
        ProfileStore s = new ProfileStore(src);
        assertTrue(s.save(makeProfile("A0B1C2D3", 16, 64, "FFFFFFFFFFFF")));

        byte[] zip = ProfileArchive.exportZip(src);
        Set<String> names = new HashSet<>();
        try (ZipInputStream zi = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) names.add(e.getName());
        }
        assertTrue(names.contains("A0B1C2D3.json"));
        assertTrue(names.contains("A0B1C2D3.mfd"));
    }

    @Test
    public void importOverwritesSameName() throws Exception {
        File dir = tempDir();
        ProfileStore s = new ProfileStore(dir);
        assertTrue(s.save(makeProfile("A0B1C2D3", 16, 64, "FFFFFFFFFFFF")));
        byte[] oldZip = ProfileArchive.exportZip(dir);

        // 改內容後再存一次
        CardProfile changed = makeProfile("A0B1C2D3", 16, 64, "123456789ABC");
        assertTrue(s.save(changed));
        assertEquals("123456789ABC", s.load("A0B1C2D3").keyA[0]);

        // 匯入舊 zip → 同名覆蓋回舊值
        int n = ProfileArchive.importZip(dir, oldZip);
        assertEquals(1, n);
        assertEquals(1, s.count());
        assertEquals("FFFFFFFFFFFF", s.load("A0B1C2D3").keyA[0]);
    }

    @Test
    public void badZipDoesNotThrow() throws Exception {
        File dir = tempDir();
        assertEquals(0, ProfileArchive.importZip(dir, "not a zip".getBytes("UTF-8")));
        assertEquals(0, ProfileArchive.importZip(dir, new byte[0]));
        assertEquals(0, ProfileArchive.importZip(dir, null));
        assertEquals(0, ProfileArchive.importZip(null, new byte[]{1, 2, 3}));
    }

    @Test
    public void badJsonEntryIsSkipped() throws Exception {
        File dir = tempDir();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ZipOutputStream zo = new ZipOutputStream(bo)) {
            zo.putNextEntry(new ZipEntry("A0B1C2D3.json"));
            zo.write(makeProfile("A0B1C2D3", 16, 64, "FFFFFFFFFFFF").toJson().getBytes("UTF-8"));
            zo.closeEntry();

            zo.putNextEntry(new ZipEntry("BAD.json"));
            zo.write("{broken".getBytes("UTF-8"));
            zo.closeEntry();

            zo.putNextEntry(new ZipEntry("note.txt"));
            zo.write("hello".getBytes("UTF-8"));
            zo.closeEntry();
        }
        int n = ProfileArchive.importZip(dir, bo.toByteArray());
        assertEquals(1, n);
        ProfileStore s = new ProfileStore(dir);
        assertNotNull(s.load("A0B1C2D3"));
        assertNull(s.load("BAD"));
    }

    @Test
    public void importIgnoresZipSlipNames() throws Exception {
        File dir = tempDir();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (ZipOutputStream zo = new ZipOutputStream(bo)) {
            zo.putNextEntry(new ZipEntry("../../evil.json"));
            zo.write(makeProfile("DEADBEEF", 16, 64, "FFFFFFFFFFFF").toJson().getBytes("UTF-8"));
            zo.closeEntry();
        }
        int n = ProfileArchive.importZip(dir, bo.toByteArray());
        // 只取 basename → 會寫成 dir/evil.json（不逃出目錄）
        assertEquals(1, n);
        assertTrue(new File(dir, "evil.json").isFile());
        assertTrue(!new File(dir.getParentFile(), "evil.json").exists());
    }
}

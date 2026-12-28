package com.helirfid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 方向 AO 純邏輯：HCE APDU 預設範本（ApduTemplates） */
public class ApduTemplatesTest {

    private static final String[] EXPECTED_NAMES = {
            "NDEF Type 4 基本",
            "EMV 支付（Visa AID）",
            "ISO 7816 通用選卡",
            "門禁自訂 AID 起手式"
    };

    private static final String[] EXPECTED_AIDS = {
            "D2760000850101",
            "A0000000031010",
            "A0000006472F0001",
            "F001020304050607"
    };

    @Test
    public void allReturnsAtLeastFourTemplatesIncludingRequiredOnes() {
        List<ApduTemplates.Template> all = ApduTemplates.all();
        assertNotNull(all);
        assertTrue("至少 4 個範本", all.size() >= 4);
        for (int i = 0; i < EXPECTED_NAMES.length; i++) {
            ApduTemplates.Template t = ApduTemplates.findByName(EXPECTED_NAMES[i]);
            assertNotNull("缺少範本：" + EXPECTED_NAMES[i], t);
            assertEquals(EXPECTED_NAMES[i], t.name);
            assertEquals(EXPECTED_AIDS[i], t.aidHex);
            assertTrue(all.contains(t));
        }
    }

    @Test
    public void allReturnsConsistentContentAcrossCalls() {
        List<ApduTemplates.Template> first = ApduTemplates.all();
        List<ApduTemplates.Template> second = ApduTemplates.all();
        assertEquals(first.size(), second.size());
        for (int i = 0; i < first.size(); i++) {
            ApduTemplates.Template a = first.get(i);
            ApduTemplates.Template b = second.get(i);
            assertEquals(a.name, b.name);
            assertEquals(a.note, b.note);
            assertEquals(a.aidHex, b.aidHex);
            assertEquals(a.script, b.script);
        }
    }

    @Test
    public void allListIsUnmodifiable() {
        List<ApduTemplates.Template> all = ApduTemplates.all();
        try {
            all.add(null);
            fail("all() 應為不可修改清單（add 應丟 UnsupportedOperationException）");
        } catch (UnsupportedOperationException expected) {
        }
        try {
            all.remove(0);
            fail("all() 應為不可修改清單（remove 應丟 UnsupportedOperationException）");
        } catch (UnsupportedOperationException expected) {
        }
        List<ApduTemplates.Template> again = ApduTemplates.all();
        assertEquals(all.size(), again.size());
        assertEquals(EXPECTED_NAMES[0], again.get(0).name);
    }

    @Test
    public void allTemplatesHaveNonBlankFieldsAndUniqueNames() {
        List<ApduTemplates.Template> all = ApduTemplates.all();
        Set<String> names = new HashSet<>();
        for (ApduTemplates.Template t : all) {
            assertNotNull(t);
            assertNotNull("name 不可為 null", t.name);
            assertNotNull("note 不可為 null", t.note);
            assertNotNull("aidHex 不可為 null", t.aidHex);
            assertNotNull("script 不可為 null", t.script);
            assertFalse("name 不可空白", t.name.trim().isEmpty());
            assertFalse("note 不可空白", t.note.trim().isEmpty());
            assertFalse("aidHex 不可空白", t.aidHex.trim().isEmpty());
            assertFalse("script 不可空白", t.script.trim().isEmpty());
            assertTrue("名稱不可重複：" + t.name, names.add(t.name));
        }
    }

    @Test
    public void allTemplateAidsAreValidAidHex() {
        for (ApduTemplates.Template t : ApduTemplates.all()) {
            String aid = t.aidHex;
            assertTrue("AID 只含 hex：" + aid, aid.matches("[0-9A-Fa-f]+"));
            assertEquals("AID 應為大寫：" + aid, aid.toUpperCase(Locale.US), aid);
            assertEquals("AID 長度需為偶數：" + aid, 0, aid.length() % 2);
            int bytes = aid.length() / 2;
            assertTrue("AID 需 5–16 bytes：" + aid + " (" + bytes + ")", bytes >= 5 && bytes <= 16);
        }
    }

    @Test
    public void allTemplateScriptsValidateWithoutErrors() {
        for (ApduTemplates.Template t : ApduTemplates.all()) {
            List<String> errors = ApduScript.validate(t.script);
            assertTrue("範本「" + t.name + "」驗證錯誤：" + errors, errors.isEmpty());
        }
    }

    @Test
    public void allTemplateScriptsParseAndContainSelectAidRule() {
        for (ApduTemplates.Template t : ApduTemplates.all()) {
            ApduScript parsed = ApduScript.parse(t.script);
            assertTrue("範本「" + t.name + "」至少 1 條規則", parsed.size() >= 1);
            String aidUpper = t.aidHex.toUpperCase(Locale.US);
            boolean found = false;
            for (ApduScript.Entry e : parsed.entries()) {
                if (e.prefixHex.startsWith("00A40400") && e.prefixHex.contains(aidUpper)) {
                    found = true;
                    assertEquals("選 AID 規則回應", "9000", e.responseHex);
                    break;
                }
            }
            assertTrue("範本「" + t.name + "」缺少含 AID 的 00A40400 選卡規則", found);
        }
    }

    @Test
    public void eachTemplateSelectRuleMatchesItsAid() {
        for (ApduTemplates.Template t : ApduTemplates.all()) {
            ApduScript parsed = ApduScript.parse(t.script);
            // 依實際 AID 長度組出 select APDU（範本 AID 不一定 7 bytes）
            int len = t.aidHex.length() / 2;
            String apdu = String.format(Locale.US, "00A40400%02X%s", len, t.aidHex);
            String response = parsed.matchHex(apdu);
            assertNotNull("範本「" + t.name + "」選 AID 應命中", response);
            assertTrue("範本「" + t.name + "」選 AID 回應應含 9000", response.endsWith("9000"));
        }
    }

    @Test
    public void findByNameReturnsMatchingTemplateForAllFour() {
        for (int i = 0; i < EXPECTED_NAMES.length; i++) {
            ApduTemplates.Template t = ApduTemplates.findByName(EXPECTED_NAMES[i]);
            assertNotNull(EXPECTED_NAMES[i], t);
            assertEquals(EXPECTED_NAMES[i], t.name);
            assertEquals(EXPECTED_AIDS[i], t.aidHex);
        }
    }

    @Test
    public void findByNameReturnsNullForUnknownName() {
        assertNull(ApduTemplates.findByName("不存在"));
        assertNull(ApduTemplates.findByName("NDEF Type 4"));
        assertNull(ApduTemplates.findByName("NDEF Type 4 基本 "));
        assertNull(ApduTemplates.findByName("emv 支付（visa aid）"));
    }

    @Test
    public void findByNameReturnsNullForNullOrEmpty() {
        assertNull(ApduTemplates.findByName(null));
        assertNull(ApduTemplates.findByName(""));
        assertNull(ApduTemplates.findByName("   "));
    }
}

package com.limelight.ui;

import com.limelight.BuildConfig;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,application=android.app.Application.class)
public class ArrowTestReportTest {
    /** tools/check_release_form.py gives the offline form the same answers and expects the same text. */
    @Test public void appWritesTheSameReportAsTheOfflineForm() throws Exception {
        JSONObject example=new JSONObject(new String(Files.readAllBytes(Paths.get("../tools/release-form.example.json")),StandardCharsets.UTF_8));
        JSONObject answers=example.getJSONObject("answers");
        JSONArray items=answers.getJSONArray("items");
        ArrowTestReport.Answers read=new ArrowTestReport.Answers(){
            private String get(String id,String field){return items.optJSONObject(Integer.parseInt(id)-1).optString(field);}
            @Override public String result(String id){return get(id,"result");}
            @Override public String screen(String id){return get(id,"screen");}
            @Override public String notes(String id){return get(id,"notes");}
        };
        assertEquals(example.getString("report"),ArrowTestReport.write(example.getJSONObject("form"),
                answers.getString("device"),read,answers.getString("observations")));
    }
    @Test public void shippedChecklistNamesThisBuild() throws Exception {
        JSONObject form=new JSONObject(new String(Files.readAllBytes(Paths.get("src/debug/assets/arrow-tests.json")),StandardCharsets.UTF_8));
        assertEquals(BuildConfig.VERSION_CODE,form.getInt("build"));
        assertTrue(BuildConfig.VERSION_NAME.toUpperCase(java.util.Locale.ROOT).endsWith(form.getString("label")));
    }
}

package com.limelight.ui;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The report both testing forms copy. The offline form writes the same text in JavaScript. */
final class ArrowTestReport {
    interface Answers {
        String result(String id);
        String screen(String id);
        String notes(String id);
    }
    private ArrowTestReport() {}

    static String totals(JSONObject form,Answers answers) throws JSONException {
        int pass=0,issue=0,skip=0,all=0;
        JSONArray groups=form.getJSONArray("groups");
        for(int g=0;g<groups.length();g++){
            JSONArray checks=groups.getJSONObject(g).getJSONArray("checks");
            for(int i=0;i<checks.length();i++,all++)switch(answers.result(checks.getJSONObject(i).getString("id"))){
                case "Pass":pass++;break;
                case "Issue":issue++;break;
                case "Skip":skip++;break;
                default:break;
            }
        }
        return pass+" passed · "+issue+(issue==1?" issue · ":" issues · ")+skip+" skipped · "+(all-pass-issue-skip)+" pending";
    }
    static String write(JSONObject form,String device,Answers answers,String observations) throws JSONException {
        StringBuilder out=new StringBuilder("Arrow "+form.getString("label")+" results\nArrow "+form.getString("version")
                +" · Build "+form.getInt("build"));
        if(!device.trim().isEmpty())out.append("\n").append(device.trim());
        out.append("\n").append(totals(form,answers));
        JSONArray groups=form.getJSONArray("groups");
        for(int g=0;g<groups.length();g++){
            JSONObject group=groups.getJSONObject(g);
            out.append("\n\n").append(group.getString("name"));
            JSONArray checks=group.getJSONArray("checks");
            for(int i=0;i<checks.length();i++){
                JSONObject check=checks.getJSONObject(i);
                String id=check.getString("id"),notes=answers.notes(id).trim();
                out.append("\n").append(id).append(" ").append(check.getString("title")).append(" · ")
                        .append(answers.result(id)).append(" · ").append(answers.screen(id));
                if(!notes.isEmpty())out.append("\n   ").append(notes.replace("\n","\n   "));
            }
        }
        if(!observations.trim().isEmpty())out.append("\n\nAnything else\n").append(observations.trim());
        return out.toString();
    }
}

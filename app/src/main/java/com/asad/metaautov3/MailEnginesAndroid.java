package com.asad.metaautov3;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

public class MailEnginesAndroid {

    public static class MailSession {
        public String email;
        public String provider; // "ruby_catchall", "ruby_cloud", or "mailtm"
        public String token;
        public int useRound;
    }

    private static class CooldownEntry {
        MailSession session;
        int uses;
        long readyAtMs;
        boolean inUse;
    }

    private static final List<CooldownEntry> cooldownPool = new ArrayList<>();
    private static final Set<String> seenOtps = new HashSet<>();
    private static final Random RNG = new Random();
    private static volatile String cachedRubyNode = "";

    private static final String[] RUBY_DOMAINS = {
        "gemail.cfd", "gmail.cfd", "cemail.cfd", "amail.cfd", "pemail.cfd"
    };
    private static final String[] FIRST_NAMES = {
        "Jack", "Liam", "Noah", "Luke", "Cole", "Evan", "Owen", "Ryan", "Kyle", "Zack",
        "Jude", "Finn", "Milo", "Theo", "Leon", "Hugo", "Axel", "Dean", "Ross", "Seth",
        "Adam", "Eric", "Troy", "Sean", "Mark", "Paul", "Mason", "Logan", "Lucas", "Ethan"
    };
    private static final String[] LAST_NAMES = {
        "Miller", "Carter", "Brooks", "Turner", "Walker", "Parker", "Cooper", "Morgan",
        "Bennett", "Foster", "Hayes", "Reed", "Collins", "Ward", "Gray", "Howard", "Price"
    };
    private static final String[] MONTHS = {
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November"
    };

    private static String resolveRubyNode() {
        if (!cachedRubyNode.isEmpty()) return cachedRubyNode;
        try {
            String swResp = httpGet("https://ads.usermatrix.my.id/api_switch.php?package_name=com.apppulse.flashmail&api_token=NoToken!", null, 3500, true);
            if (swResp != null) {
                JSONObject jo = new JSONObject(swResp);
                JSONObject sw = jo.optJSONObject("switches");
                if (sw != null) {
                    String n10 = sw.optString("switch_10_note", "").trim();
                    if (!n10.isEmpty() && n10.contains(".")) {
                        String noScheme = n10.replaceFirst("(?i)^https?://", "").replaceAll("/+$", "");
                        if (noScheme.matches("^\\d+\\.\\d+\\.\\d+\\.\\d+.*") || noScheme.contains(":")) {
                            cachedRubyNode = "http://" + noScheme;
                        } else {
                            cachedRubyNode = n10.startsWith("http") ? n10.replaceAll("/+$", "") : ("https://" + noScheme);
                        }
                        return cachedRubyNode;
                    }
                }
            }
        } catch (Exception ignored) {}
        return "http://62.169.24.220:3000";
    }

    public static String makeCapitalPrefixPassword(String email) {
        String prefix = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        prefix = prefix.replaceAll("[^a-zA-Z0-9]", "");
        if (prefix.isEmpty()) prefix = "metauser9";
        char[] arr = prefix.toCharArray();
        boolean capped = false;
        for (int i = 0; i < arr.length; i++) {
            if (Character.isLetter(arr[i])) {
                arr[i] = Character.toUpperCase(arr[i]);
                capped = true;
                break;
            }
        }
        String pwd = new String(arr);
        if (!capped) pwd = "M" + pwd;
        if (!pwd.matches(".*\\d.*")) pwd += "11";
        while (pwd.length() < 8) pwd += "9";
        return pwd;
    }

    public static void prepareNextRoundIdentity(MailSession m1) {
        String fn = FIRST_NAMES[RNG.nextInt(FIRST_NAMES.length)];
        String ln = LAST_NAMES[RNG.nextInt(LAST_NAMES.length)];
        BotSharedState.currentFullName = fn + " " + ln;
        BotSharedState.currentFirstEmail = m1.email;
        BotSharedState.currentPassword = makeCapitalPrefixPassword(m1.email);
        String slug = (fn + ln).toLowerCase().replaceAll("[^a-z0-9]", "");
        BotSharedState.currentSecondBabaEmail = slug + "1122@" + BotSharedState.babaDomain;
        BotSharedState.currentDobDay = String.valueOf(3 + RNG.nextInt(24));
        BotSharedState.currentDobMonth = MONTHS[RNG.nextInt(MONTHS.length)];
        BotSharedState.currentDobYear = String.valueOf(1992 + RNG.nextInt(7));
    }

    public static synchronized MailSession acquireFirstEmail() {
        long now = System.currentTimeMillis();
        for (CooldownEntry ce : cooldownPool) {
            if (!ce.inUse && ce.uses < 3 && now >= ce.readyAtMs) {
                ce.inUse = true;
                ce.session.useRound = ce.uses + 1;
                BotSharedState.log("♻️ Cooldown Ruby Mail تیار (" + ce.session.useRound + "/3): " + ce.session.email);
                return ce.session;
            }
        }

        // 1) Verified Native Ruby Mail Catch-All Node (http://62.169.24.220:3000/get-messages/<email>)
        try {
            String chars = "abcdefghjkmnpqrstuvwxyz23456789";
            StringBuilder sb = new StringBuilder();
            sb.append((char) ('a' + RNG.nextInt(26)));
            for (int i = 0; i < 6; i++) sb.append(chars.charAt(RNG.nextInt(chars.length())));
            sb.append(2 + RNG.nextInt(8));
            String dom = RUBY_DOMAINS[RNG.nextInt(RUBY_DOMAINS.length)];
            String cand = sb.toString() + "@" + dom;
            String probe = httpGet(resolveRubyNode() + "/get-messages/" + cand, null, 3000, true);
            if (probe != null && probe.trim().startsWith("{")) {
                MailSession ms = new MailSession();
                ms.email = cand;
                ms.provider = "ruby_catchall";
                ms.token = "";
                ms.useRound = 1;
                return ms;
            }
        } catch (Exception ignored) {}

        // 2) Built-in Cloud Mail.tm API Fallback
        try {
            String domResp = httpGet("https://api.mail.tm/domains", null, 4000, false);
            if (domResp != null) {
                JSONObject dj = new JSONObject(domResp);
                JSONArray members = dj.optJSONArray("hydra:member");
                if (members != null && members.length() > 0) {
                    String dom = members.getJSONObject(0).getString("domain");
                    String chars = "abcdefghijklmnopqrstuvwxyz0123456789";
                    StringBuilder sb = new StringBuilder();
                    sb.append((char) ('a' + RNG.nextInt(26)));
                    for (int i = 0; i < 6; i++) sb.append(chars.charAt(RNG.nextInt(chars.length())));
                    sb.append(RNG.nextInt(10));
                    String addr = sb.toString() + "@" + dom;
                    String pw = "Rb#" + sb + "99";

                    JSONObject body = new JSONObject();
                    body.put("address", addr);
                    body.put("password", pw);
                    httpPostJson("https://api.mail.tm/accounts", body.toString(), 4000);
                    String tokResp = httpPostJson("https://api.mail.tm/token", body.toString(), 4000);
                    if (tokResp != null) {
                        String tok = new JSONObject(tokResp).optString("token", "");
                        if (!tok.isEmpty()) {
                            MailSession ms = new MailSession();
                            ms.email = addr;
                            ms.provider = "mailtm";
                            ms.token = tok;
                            ms.useRound = 1;
                            return ms;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        MailSession ms = new MailSession();
        String user = "" + (char)('a' + RNG.nextInt(26)) + (10000 + RNG.nextInt(89999)) + "9";
        ms.email = user + "@gemail.cfd";
        ms.provider = "ruby_catchall";
        ms.token = "";
        ms.useRound = 1;
        return ms;
    }

    public static synchronized void markFirstMailDeletedAndStartCooldown(MailSession ms) {
        long waitMs = BotSharedState.cooldownMinutes * 60L * 1000L;
        for (CooldownEntry ce : cooldownPool) {
            if (ce.session.email.equalsIgnoreCase(ms.email)) {
                ce.uses++;
                ce.inUse = false;
                ce.readyAtMs = System.currentTimeMillis() + waitMs;
                return;
            }
        }
        CooldownEntry n = new CooldownEntry();
        n.session = ms;
        n.uses = 1;
        n.inUse = false;
        n.readyAtMs = System.currentTimeMillis() + waitMs;
        cooldownPool.add(n);
    }

    public static String extractStrictMetaOtp(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String clean = raw.replaceAll("(?is)<style[^>]*>.*?</style>", " ")
                          .replaceAll("(?is)<script[^>]*>.*?</script>", " ")
                          .replaceAll("#[0-9a-fA-F]{6}\\b", " ")
                          .replaceAll("<[^>]+>", " ");
        String low = clean.toLowerCase();
        if (!low.contains("confirmation code") && !low.contains("meta") && !low.contains("security code") && !low.contains("otp:")) {
            return "";
        }
        String[] patterns = {
            "(?i)\\b(\\d{6})\\s+is\\s+your\\s+(?:confirmation|security|verification|meta)\\s+code\\b",
            "(?i)(?:OTP|confirmation\\s*code|security\\s*code|code\\s*is)[:\\s\\-]*(\\d{6})\\b",
            "(?i)\\b(\\d{6})\\s+is\\s+your\\b"
        };
        for (String p : patterns) {
            Matcher m = Pattern.compile(p).matcher(clean);
            while (m.find()) {
                String code = m.group(1);
                if (!code.equals("008192") && !code.equals("000000") && !seenOtps.contains(code)) {
                    seenOtps.add(code);
                    return code;
                }
            }
        }
        return "";
    }

    public static String pollFirstEmailOtp(MailSession ms, int maxWaitSec) {
        long deadline = System.currentTimeMillis() + (maxWaitSec * 1000L);
        while (System.currentTimeMillis() < deadline && BotSharedState.running && !BotSharedState.skipRequested) {
            if (!BotSharedState.manualOtpOverride.isEmpty()) {
                String m = BotSharedState.manualOtpOverride;
                BotSharedState.manualOtpOverride = "";
                return m;
            }
            try {
                if ("mailtm".equals(ms.provider) && ms.token != null && !ms.token.isEmpty()) {
                    String list = httpGet("https://api.mail.tm/messages", "Bearer " + ms.token, 3500, false);
                    if (list != null) {
                        JSONArray arr = new JSONObject(list).optJSONArray("hydra:member");
                        if (arr != null && arr.length() > 0) {
                            for (int i = 0; i < Math.min(3, arr.length()); i++) {
                                JSONObject msg = arr.getJSONObject(i);
                                String mid = msg.optString("id");
                                String detail = httpGet("https://api.mail.tm/messages/" + mid, "Bearer " + ms.token, 3500, false);
                                String c = extractStrictMetaOtp(msg.optString("subject") + " " + detail);
                                if (!c.isEmpty()) return c;
                            }
                        }
                    }
                } else {
                    String[] nodes = {"http://62.169.24.220:3000", resolveRubyNode()};
                    for (String node : nodes) {
                        String u = node + "/get-messages/" + URLEncoder.encode(ms.email, "UTF-8");
                        String r = httpGet(u, null, 3500, true);
                        if (r != null && r.trim().startsWith("{")) {
                            JSONObject rj = new JSONObject(r);
                            JSONArray msgs = rj.optJSONArray("messages");
                            if (msgs != null) {
                                for (int i = 0; i < msgs.length(); i++) {
                                    JSONObject item = msgs.optJSONObject(i);
                                    if (item == null) continue;
                                    String rawData = item.optString("data", "");
                                    String blob = rawData;
                                    if (rawData.trim().startsWith("{")) {
                                        JSONObject inner = new JSONObject(rawData);
                                        blob = inner.optString("subject") + "\n" + inner.optString("text") + "\n" + inner.optString("html");
                                    }
                                    String c = extractStrictMetaOtp(blob);
                                    if (!c.isEmpty()) return c;
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
            try { Thread.sleep(2200); } catch (InterruptedException ignored) {}
        }
        return "";
    }

    public static String pollDownloaderBabaOtp(String babaEmail, int maxWaitSec) {
        long deadline = System.currentTimeMillis() + (maxWaitSec * 1000L);
        String[] urls = {
            "https://" + BotSharedState.babaDomain + "/worker/?email=" + babaEmail,
            "https://" + BotSharedState.babaDomain + "/number/?email=" + babaEmail,
            "https://" + BotSharedState.babaDomain + "/api/messages/" + babaEmail
        };
        while (System.currentTimeMillis() < deadline && BotSharedState.running && !BotSharedState.skipRequested) {
            if (!BotSharedState.manualOtpOverride.isEmpty()) {
                String m = BotSharedState.manualOtpOverride;
                BotSharedState.manualOtpOverride = "";
                return m;
            }
            for (String u : urls) {
                try {
                    String html = httpGet(u, null, 3000, false);
                    String c = extractStrictMetaOtp(html);
                    if (!c.isEmpty()) return c;
                } catch (Exception ignored) {}
            }
            try { Thread.sleep(2200); } catch (InterruptedException ignored) {}
        }
        return "";
    }

    private static String httpGet(String urlStr, String authHeader, int timeoutMs, boolean okhttpUa) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(timeoutMs);
        conn.setReadTimeout(timeoutMs);
        if (okhttpUa) {
            conn.setRequestProperty("User-Agent", "okhttp/4.12.0");
            conn.setRequestProperty("Accept-Encoding", "gzip");
            conn.setRequestProperty("Connection", "Keep-Alive");
        } else {
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/131.0.0.0 Mobile");
        }
        if (authHeader != null) conn.setRequestProperty("Authorization", authHeader);
        int code = conn.getResponseCode();
        if (code >= 200 && code < 300) {
            InputStream is = conn.getInputStream();
            String enc = conn.getContentEncoding();
            if (enc != null && enc.toLowerCase().contains("gzip")) {
                is = new GZIPInputStream(is);
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            is.close();
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        }
        return null;
    }

    private static String httpPostJson(String urlStr, String jsonBody, int timeoutMs) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestMethod("POST");
        conn.setConnectTimeout(timeoutMs);
        conn.setReadTimeout(timeoutMs);
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        if (code >= 200 && code < 300) {
            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();
            return sb.toString();
        }
        return null;
    }
}

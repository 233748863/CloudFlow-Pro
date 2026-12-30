package com.cloudflow.auth.im;

import org.springframework.stereotype.Component;

@Component
public class ImConnectionProbe {
    private final WeComHttp weComHttp;
    private final DingTalkHttp dingTalkHttp;
    private final FeishuHttp feishuHttp;

    public ImConnectionProbe() {
        this(new WeComHttp(), new DingTalkHttp(), new FeishuHttp());
    }

    ImConnectionProbe(WeComHttp weComHttp) {
        this(weComHttp, new DingTalkHttp(), new FeishuHttp());
    }

    ImConnectionProbe(WeComHttp weComHttp, DingTalkHttp dingTalkHttp, FeishuHttp feishuHttp) {
        this.weComHttp = weComHttp;
        this.dingTalkHttp = dingTalkHttp;
        this.feishuHttp = feishuHttp;
    }

    public void test(WeComCredentials credentials) {
        WeComSdk.fetchToken(credentials, weComHttp);
    }

    public void test(ImProviderCredentials credentials) {
        if (credentials == null) {
            throw ImFailure.configuration();
        }
        if (ImProviderTypes.WECOM.equals(credentials.imType())) {
            WeComSdk.fetchToken(credentials.toWeComCredentials(), weComHttp);
        } else if (ImProviderTypes.DINGTALK.equals(credentials.imType())) {
            DingTalkSdk.fetchToken(credentials, dingTalkHttp);
        } else if (ImProviderTypes.FEISHU.equals(credentials.imType())) {
            FeishuSdk.fetchToken(credentials, feishuHttp);
        } else {
            throw ImFailure.unsupported();
        }
    }
}

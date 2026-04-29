package com.niuma.roaster.service;

import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

@Component
public class SensitiveWordFilter {

    private static final Set<String> SENSITIVE_WORDS = new HashSet<>(Arrays.asList(
        "杀", "死", "砍", "暴力", "恐怖", "炸弹", "枪", "刀",
        "强奸", "性侵", "裸体", "黄色", "淫秽",
        "毒品", "吸毒", "贩毒", "赌博", "诈骗",
        "傻逼", "操你", "妈的", "王八蛋", "畜生",
        "去死", "滚蛋", "废物", "垃圾", "贱人"
    ));

    public String filter(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }

        String result = text;
        for (String word : SENSITIVE_WORDS) {
            if (result.contains(word)) {
                String replacement = word.length() <= 2 ? "**" : "***";
                result = result.replace(word, replacement);
            }
        }
        return result;
    }
}
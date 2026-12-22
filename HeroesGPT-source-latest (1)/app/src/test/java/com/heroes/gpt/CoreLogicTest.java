package com.heroes.gpt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** v80.0: اختبارات وحدة للمنطق النقي — بلا أندرويد. */
public class CoreLogicTest {

    @Test public void teamLabelsAreStable() {
        assertEquals("دردشة فورية", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_CHAT));
        assertEquals("فريق هيروس", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_HEROES));
        assertEquals("Leader + Workers", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_LEADER));
        assertEquals("Pipeline", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_PIPELINE));
        assertEquals("Doer + Checker", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_CHECKER));
    }

    @Test public void specialistLabelsExist() {
        assertEquals("مصمم 3D", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_DESIGN));
        assertEquals("مدقّق واختبار", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_TEST));
        assertEquals("نشر وإطلاق", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_DEPLOY));
        assertEquals("فريق كامل", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_FULL));
        assertEquals("Solo", HeroesAllAgent.teamLabel(HeroesAllAgent.TEAM_SOLO));
    }

    @Test public void greetingIsRecognisedAsChat() {
        assertTrue(HeroesAllAgent.isChatMessage("مرحبا"));
        assertTrue(HeroesAllAgent.isChatMessage("hello"));
        assertTrue(HeroesAllAgent.isChatMessage("كيف حالك؟"));
    }

    @Test public void buildRequestIsNotChat() {
        assertFalse(HeroesAllAgent.isChatMessage("ابنِ لي متجر إلكتروني كامل مع سلة"));
        assertFalse(HeroesAllAgent.isChatMessage("build an android app with login"));
    }
}

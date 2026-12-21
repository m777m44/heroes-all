package com.heroes.gpt;

/** قائمة شاشات مركز MM — تُستخدم في الفحص الذاتي. */
final class MmScreens {
    private MmScreens() { }

    static int count() {
        return new Class<?>[]{
                MmHubActivity.class, MmApisActivity.class, MmSkillsActivity.class,
                MmResourcesActivity.class, MmSttActivity.class, MmVoiceWebActivity.class,
                MmBuildToolsActivity.class, MmDesktopActivity.class, MmDiagnoseActivity.class,
                MmIntegrationsActivity.class, MmLockActivity.class
        }.length;
    }
}

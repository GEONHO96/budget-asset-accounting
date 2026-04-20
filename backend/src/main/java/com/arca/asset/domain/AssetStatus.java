package com.arca.asset.domain;

public enum AssetStatus {
    /** 사용 중. 감가상각 대상. */
    ACTIVE,
    /** 내용연수 만료로 장부가가 잔존가치까지 도달. 이후 상각 제외. */
    FULLY_DEPRECIATED,
    /** 처분 완료. 원장 반영됨. */
    DISPOSED,
    /** 손상차손 처리. (M6 범위 밖 — 향후 확장) */
    IMPAIRED
}

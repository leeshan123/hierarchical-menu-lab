package com.example.menulab.menu;

import org.springframework.stereotype.Component;

@Component
public class PrefixMenuRules {

    public int getDepth(String mId) {
        if (mId == null || mId.length() != 10) {
            throw new IllegalArgumentException("mId는 10자리여야 합니다.");
        }
        if (!mId.substring(4, 6).equals("00")) {
            return 3;
        }
        if (!mId.substring(2, 4).equals("00")) {
            return 2;
        }
        return 1;
    }

    public String getParentMId(String mId) {
        int depth = getDepth(mId);
        if (depth == 1) {
            return null;
        }
        if (depth == 2) {
            return mId.substring(0, 2) + "00000000";
        }
        return mId.substring(0, 4) + "000000";
    }

    public boolean isActive(String currentMId, String menuMId) {
        if (currentMId == null || currentMId.length() != 10) {
            return false;
        }

        int depth = getDepth(menuMId);
        int endIndex = depth * 2;
        return currentMId.substring(0, endIndex).equals(menuMId.substring(0, endIndex));
    }

    public String createNextMId(String parentMId, int lastSequence) {
        int next = lastSequence + 1;
        if (parentMId == null || parentMId.isBlank()) {
            return "%02d00000000".formatted(next);
        }

        int parentDepth = getDepth(parentMId);
        if (parentDepth == 1) {
            return parentMId.substring(0, 2) + "%02d000000".formatted(next);
        }
        if (parentDepth == 2) {
            return parentMId.substring(0, 4) + "%02d0000".formatted(next);
        }

        throw new IllegalArgumentException("학습 프로젝트에서는 3뎁스까지만 생성합니다.");
    }

    public String childLikePattern(String mId) {
        int depth = getDepth(mId);
        if (depth == 1) {
            return mId.substring(0, 2) + "%";
        }
        if (depth == 2) {
            return mId.substring(0, 4) + "%";
        }
        return mId.substring(0, 6) + "%";
    }
}

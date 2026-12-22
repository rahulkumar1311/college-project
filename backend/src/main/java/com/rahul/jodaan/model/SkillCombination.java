package com.rahul.jodaan.model;

/**
 * Represents a two-skill combination and its exact incremental benefit over learning either skill alone.
 */
public class SkillCombination {
    private String firstSkill;
    private String secondSkill;
    private int singleGainFirst;
    private int singleGainSecond;
    private int combinationOnlyGain;
    private int totalNewMatches;
    private int beforeMatches;
    private int afterMatches;
    private String explanation;

    public SkillCombination() {}

    public SkillCombination(String firstSkill, String secondSkill, int singleGainFirst, int singleGainSecond,
                            int combinationOnlyGain, int beforeMatches, String explanation) {
        this.firstSkill = firstSkill;
        this.secondSkill = secondSkill;
        this.singleGainFirst = singleGainFirst;
        this.singleGainSecond = singleGainSecond;
        this.combinationOnlyGain = combinationOnlyGain;
        this.totalNewMatches = singleGainFirst + singleGainSecond + combinationOnlyGain;
        this.beforeMatches = beforeMatches;
        this.afterMatches = beforeMatches + this.totalNewMatches;
        this.explanation = explanation;
    }

    public String getLabel() {
        if (secondSkill == null || secondSkill.isBlank()) return firstSkill;
        return firstSkill + " + " + secondSkill;
    }

    public String getFirstSkill() { return firstSkill; }
    public void setFirstSkill(String firstSkill) { this.firstSkill = firstSkill; }

    public String getSecondSkill() { return secondSkill; }
    public void setSecondSkill(String secondSkill) { this.secondSkill = secondSkill; }

    public int getSingleGainFirst() { return singleGainFirst; }
    public void setSingleGainFirst(int singleGainFirst) { this.singleGainFirst = singleGainFirst; }

    public int getSingleGainSecond() { return singleGainSecond; }
    public void setSingleGainSecond(int singleGainSecond) { this.singleGainSecond = singleGainSecond; }

    public int getCombinationOnlyGain() { return combinationOnlyGain; }
    public void setCombinationOnlyGain(int combinationOnlyGain) { this.combinationOnlyGain = combinationOnlyGain; }

    public int getTotalNewMatches() { return totalNewMatches; }
    public void setTotalNewMatches(int totalNewMatches) { this.totalNewMatches = totalNewMatches; }

    public int getBeforeMatches() { return beforeMatches; }
    public void setBeforeMatches(int beforeMatches) { this.beforeMatches = beforeMatches; }

    public int getAfterMatches() { return afterMatches; }
    public void setAfterMatches(int afterMatches) { this.afterMatches = afterMatches; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}

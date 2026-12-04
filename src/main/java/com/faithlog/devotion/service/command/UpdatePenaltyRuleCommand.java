package com.faithlog.devotion.service.command;

public record UpdatePenaltyRuleCommand(
	Long ruleId,
	Long requesterId,
	int requiredCount,
	int baseAmount,
	int amountPerUnit,
	boolean isActive,
	Integer maxAmount
) {
	public UpdatePenaltyRuleCommand(Long ruleId, Long requesterId, int requiredCount, int baseAmount, int amountPerUnit, boolean isActive) {
		this(ruleId, requesterId, requiredCount, baseAmount, amountPerUnit, isActive, null);
	}
}

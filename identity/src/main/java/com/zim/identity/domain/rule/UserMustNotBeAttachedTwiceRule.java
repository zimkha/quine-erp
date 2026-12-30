package com.zim.identity.domain.rule;

import com.zim.shared.domain.BusinessRule;

/** A user is attached to a given store at most once. */
public record UserMustNotBeAttachedTwiceRule(
    boolean alreadyAttached
) implements BusinessRule {

  @Override
  public boolean isBroken() {
    return alreadyAttached;
  }

  @Override
  public String code() {
    return "USER_ALREADY_ATTACHED_TO_STORE";
  }

  @Override
  public String message() {
    return "The user is already attached to this store";
  }
}

package com.zim.catalog.domain.valueobject;

import com.zim.catalog.domain.exception.InvalidValueException;

/** The closed list of units the platform offers. */
public enum UnitOfMeasure {
  PIECE, BAG, BOX, KG, LITRE, METRE;

  /** Exact match: {@code bag} is not {@code BAG}. */
  public static UnitOfMeasure parse(String value) {
    for (UnitOfMeasure unit : values()) {
      if (unit.name().equals(value)) {
        return unit;
      }
    }
    throw new InvalidValueException("INVALID_UNIT", "Unknown unit of measure");
  }
}

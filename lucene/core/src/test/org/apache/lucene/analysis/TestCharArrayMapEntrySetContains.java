/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.lucene.analysis;

import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.List;
import org.apache.lucene.tests.util.LuceneTestCase;

/** Regression for distinguishing absent keys from present null-valued mappings. */
public class TestCharArrayMapEntrySetContains extends LuceneTestCase {
  public void testNullValueMembership() {
    for (boolean ignoreCase : new boolean[] {false, true}) {
      CharArrayMap<Integer> map = new CharArrayMap<>(1, ignoreCase);
      map.put("present", null);
      map.put("valued", 3);
      String present = ignoreCase ? "PRESENT" : "present";
      for (CharArrayMap<Integer> view :
          List.of(map, CharArrayMap.unmodifiableMap(map), CharArrayMap.copy(map))) {
        assertTrue(view.entrySet().contains(new SimpleImmutableEntry<>(present, null)));
        assertTrue(
            view.entrySet().contains(new SimpleImmutableEntry<>(present.toCharArray(), null)));
        assertFalse(view.entrySet().contains(new SimpleImmutableEntry<>("missing", null)));
        assertFalse(
            view.entrySet().contains(new SimpleImmutableEntry<>("missing".toCharArray(), null)));
        assertTrue(view.entrySet().contains(new SimpleImmutableEntry<>("valued", 3)));
        assertFalse(view.entrySet().contains(new SimpleImmutableEntry<>("valued", null)));
        assertFalse(view.entrySet().contains(new SimpleImmutableEntry<>(present, 3)));
        assertFalse(view.entrySet().contains(new SimpleImmutableEntry<>("missing", 3)));
        assertFalse(view.entrySet().contains("not an entry"));
        expectThrows(
            NullPointerException.class,
            () -> view.entrySet().contains(new SimpleImmutableEntry<>(null, null)));
      }
    }
  }

  public void testEmptyMapMembership() {
    for (CharArrayMap<Integer> map :
        List.<CharArrayMap<Integer>>of(new CharArrayMap<>(0, false), CharArrayMap.emptyMap())) {
      assertFalse(map.entrySet().contains(new SimpleImmutableEntry<>("missing", null)));
      assertFalse(map.entrySet().contains(new SimpleImmutableEntry<>("missing", 3)));
    }
  }

  private static final class SingleConversionKey {
    private final String spelling;
    private int calls;

    SingleConversionKey(String spelling) {
      this.spelling = spelling;
    }

    @Override
    public String toString() {
      if (++calls != 1) {
        throw new AssertionError("key converted more than once");
      }
      return spelling;
    }
  }

  public void testBuiltInNullLookupConvertsKeyOnce() {
    CharArrayMap<Integer> map = new CharArrayMap<>(1, false);
    map.put("present", null);
    for (CharArrayMap<Integer> view : List.of(map, CharArrayMap.unmodifiableMap(map))) {
      var present = new SingleConversionKey("present");
      var missing = new SingleConversionKey("missing");
      assertTrue(view.entrySet().contains(new SimpleImmutableEntry<>(present, null)));
      assertFalse(view.entrySet().contains(new SimpleImmutableEntry<>(missing, null)));
      assertEquals(1, present.calls);
      assertEquals(1, missing.calls);
    }
    var untouched = new SingleConversionKey("missing");
    assertFalse(
        CharArrayMap.emptyMap().entrySet().contains(new SimpleImmutableEntry<>(untouched, null)));
    assertEquals(0, untouched.calls);
  }

  private static final class ExternalMap extends CharArrayMap<Integer> {
    private int lookups;
    private int membershipChecks;

    ExternalMap() {
      super(1, false);
    }

    @Override
    public Integer get(Object key) {
      lookups++;
      return super.get(key);
    }

    @Override
    public boolean containsKey(Object key) {
      membershipChecks++;
      return super.containsKey(key);
    }
  }

  public void testSubclassRetainsVirtualLookupAndSingleConversion() {
    ExternalMap map = new ExternalMap();
    map.put("present", null);
    var key = new SingleConversionKey("present");
    assertTrue(map.entrySet().contains(new SimpleImmutableEntry<>(key, null)));
    assertEquals(1, key.calls);
    assertEquals(1, map.lookups);
    assertEquals(0, map.membershipChecks);
  }
}

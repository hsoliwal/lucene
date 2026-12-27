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
package org.apache.lucene.demo;

import java.time.Instant;
import org.apache.lucene.demo.ZoneStatusQuery.Scope;
import org.apache.lucene.demo.ZoneStatusQuery.State;
import org.apache.lucene.tests.util.LuceneTestCase;

public class TestZoneStatusQuery extends LuceneTestCase {
  public void testExactTermAndExpiry() {
    var now = Instant.parse("2026-01-01T00:00:00Z");
    var expiry = now.plusSeconds(5);
    var scope = new Scope("A", "B", "G", "west", 1, "TEMPERATURE");
    var other = new Scope("A", "B", "G", "west", 2, "TEMPERATURE");
    var doc = ZoneStatusQuery.row(true, scope, State.CONFLICT, expiry, now).orElseThrow();
    var term = ZoneStatusQuery.query(true, scope).orElseThrow().getTerm();
    assertEquals("scope", term.field());
    assertEquals(doc.get("scope"), term.text());
    assertEquals(
        State.CONFLICT, ZoneStatusQuery.result(true, scope, 1, doc, now).orElseThrow());
    assertTrue(ZoneStatusQuery.result(true, scope, 2, doc, now).isEmpty());
    assertTrue(ZoneStatusQuery.result(true, other, 1, doc, now).isEmpty());
    assertTrue(ZoneStatusQuery.result(true, scope, 1, doc, expiry).isEmpty());
    assertTrue(ZoneStatusQuery.result(false, scope, 1, doc, now).isEmpty());
    assertTrue(ZoneStatusQuery.query(false, scope).isEmpty());
    assertTrue(ZoneStatusQuery.row(false, scope, State.UNKNOWN, expiry, now).isEmpty());
    assertTrue(ZoneStatusQuery.row(true, scope, State.UNKNOWN, now, now).isEmpty());
  }

  public void testMalformedScope() {
    var tenant = "A".repeat(64);
    assertEquals(tenant, new Scope(tenant, "B", "G", "D", 1, "E").tenant());
    expectThrows(IllegalArgumentException.class, () -> new Scope("A", "B", "G", "D", 1, "e"));
    expectThrows(IllegalArgumentException.class, () -> new Scope("A:B", "C", "G", "D", 1, "E"));
    expectThrows(IllegalArgumentException.class, () -> new Scope("A", "B", "G", "D", -1, "E"));
  }
}

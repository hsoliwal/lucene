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
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.regex.Pattern;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.TermQuery;

/** Exact status lookup within an isolated, authorized snapshot. */
final class ZoneStatusQuery {
  private static final Pattern CODE = Pattern.compile("[A-Za-z0-9_-]{1,64}");

  private static final Pattern CAPABILITY = Pattern.compile("[A-Z0-9_]{1,64}");

  private ZoneStatusQuery() {}

  enum State {
    UNKNOWN,
    CONFLICT,
    ESTIMATE
  }

  /** Each component excludes the delimiter, keeping the composite term unambiguous. */
  record Scope(
      String tenant, String venue, String floor, String zone, long revision, String capability) {
    Scope {
      for (String part : new String[] {tenant, venue, floor, zone, capability}) {
        if (part == null || !CODE.matcher(part).matches()) {
          throw new IllegalArgumentException("Invalid scope");
        }
      }
      if (revision < 0 || !CAPABILITY.matcher(capability).matches()) {
        throw new IllegalArgumentException("Invalid revision or capability");
      }
    }

    private String key() {
      return String.join(":", tenant, venue, floor, zone, Long.toString(revision), capability);
    }
  }

  /** Index only reviewed state, a scoped lookup key and an expiry. */
  static Optional<Document> row(
      boolean approved, Scope scope, State status, Instant expires, Instant now) {
    if (!approved || !now.isBefore(expires)) {
      return Optional.empty();
    }
    var doc = new Document();
    doc.add(new StringField("scope", scope.key(), Field.Store.YES));
    doc.add(new StringField("status", status.name(), Field.Store.YES));
    doc.add(new StringField("expires", expires.toString(), Field.Store.YES));
    return Optional.of(doc);
  }

  /** Ask for two hits so duplicate live rows can be rejected. */
  static Optional<TermQuery> query(boolean authorized, Scope requested) {
    if (!authorized) {
      return Optional.empty();
    }
    return Optional.of(new TermQuery(new Term("scope", requested.key())));
  }

  /** Check authority and expiry again after retrieving the stored fields. */
  static Optional<State> result(
      boolean authorized, Scope requested, int hits, Document doc, Instant now) {
    if (!authorized || hits != 1 || doc == null || !requested.key().equals(doc.get("scope"))) {
      return Optional.empty();
    }
    String expires = doc.get("expires");
    String status = doc.get("status");
    if (expires == null || status == null) {
      return Optional.empty();
    }
    try {
      return now.isBefore(Instant.parse(expires))
          ? Optional.of(State.valueOf(status))
          : Optional.empty();
    } catch (DateTimeParseException | IllegalArgumentException invalid) {
      return Optional.empty();
    }
  }
}

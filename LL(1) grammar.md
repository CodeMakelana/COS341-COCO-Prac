# Left factoring the two conflicts

Scope: **only** the two conflicting cells, `M[INSTR, UDN]` and `M[TERM, UDN]`.

`UDN` abbreviates `USER-DEFINED-NAME`.

---

## 1. Conflict 1: `INSTR`

### 1a. Inline, to bring the shared prefix to one level

The two conflicting alternatives are rules 15 and 18, but the prefix they share
is not visible until you substitute the bodies of `ASSIGN` (rule 22) and `CALL`
(rule 19) into them:

```text
15.  INSTR  -> ASSIGN                    22.  ASSIGN -> UDN = TERM
18.  INSTR  -> CALL                      19.  CALL   -> UDN ( INPUT )
```

substituting:

```text
INSTR  ->  UDN = TERM
INSTR  ->  UDN ( INPUT )
```

Now the common prefix `UDN` is plain to see.

### 1b. Factor the prefix out

```text
INSTR       ->  UDN INSTR_TAIL
INSTR_TAIL  ->  = TERM
INSTR_TAIL  ->  ( INPUT )
```

The decision that used to need two tokens of lookahead now happens inside
`INSTR_TAIL`, by which point the `UDN` has already been consumed and the
distinguishing token is the current one.

---

## 2. Conflict 2: `TERM`

### 2a. Inline

```text
23.  TERM  -> UDN                        19.  CALL -> UDN ( INPUT )
25.  TERM  -> CALL
```

substituting:

```text
TERM  ->  UDN
TERM  ->  UDN ( INPUT )
```

### 2b. Factor

Here one alternative **is** the prefix, with nothing after it. That remainder is
the empty string, so the tail gets an `ε` production:

```text
TERM       ->  UDN TERM_TAIL
TERM_TAIL  ->  ε
TERM_TAIL  ->  ( INPUT )
```

This is the prefix-is-a-whole-alternative variant of left factoring, the same
shape as the optional-`else` case in Tutorial 4.

---

## 3. What happens to `CALL` and `ASSIGN`

After the inlining, count the remaining references:

| Non-terminal | Was referenced from | After step 4 |
| --- | --- | --- |
| `ASSIGN` | rule 15 only | rule 15 is gone, so `ASSIGN` is unreachable |
| `CALL` | rules 18 and 25 | both gone, so `CALL` is unreachable |

Unreachable non-terminals and their productions leave the grammar. So rules 15,
18, 19, 22, 23 and 25 are all removed.

---

## 4. The transformed production set

Rules keep their original numbers wherever they are unchanged, so cross
references between `grammar.md` and this file stay valid. New productions are
numbered from 43.

```text
 0.  SPL_PROG    ->  P $

 1.  P           ->  V_DECL : F_DECL : ALGO

 2.  V_DECL      ->  ε
 3.  V_DECL      ->  USER-DEFINED-NAME V_DECL

 4.  F_DECL      ->  ε
 5.  F_DECL      ->  F_TYPE F_DECL

 6.  F_TYPE      ->  void USER-DEFINED-NAME ( V_DECL ) { P return }
 7.  F_TYPE      ->  num USER-DEFINED-NAME ( V_DECL ) { P return ( TERM ) }

 8.  ALGO        ->  ε
 9.  ALGO        ->  INSTR ; ALGO

10.  OUTP        ->  ( TERM )
11.  OUTP        ->  STRING

12.  INSTR       ->  print OUTP
13.  INSTR       ->  nop
14.  INSTR       ->  comment STRING
16.  INSTR       ->  BRANCH
17.  INSTR       ->  LOOP
43.  INSTR       ->  USER-DEFINED-NAME INSTR_TAIL          <- new

44.  INSTR_TAIL  ->  = TERM                                <- new
45.  INSTR_TAIL  ->  ( INPUT )                             <- new

20.  INPUT       ->  ε
21.  INPUT       ->  TERM INPUT

24.  TERM        ->  NUM
26.  TERM        ->  mod ( TERM TERM )
27.  TERM        ->  add ( TERM TERM )
28.  TERM        ->  sub ( TERM TERM )
29.  TERM        ->  mul ( TERM TERM )
30.  TERM        ->  div ( TERM TERM )
31.  TERM        ->  neg ( TERM )
46.  TERM        ->  USER-DEFINED-NAME TERM_TAIL           <- new

47.  TERM_TAIL   ->  ε                                     <- new
48.  TERM_TAIL   ->  ( INPUT )                             <- new

32.  BRANCH      ->  if BOOL then { ALGO } else { ALGO }

33.  BOOL        ->  not ( BOOL )
34.  BOOL        ->  and ( BOOL BOOL )
35.  BOOL        ->  or ( BOOL BOOL )
36.  BOOL        ->  eq ( TERM TERM )
37.  BOOL        ->  larger ( TERM TERM )
38.  BOOL        ->  lesser ( TERM TERM )

39.  LOOP        ->  COND BOOL do { ALGO }
40.  LOOP        ->  do { ALGO } COND BOOL

41.  COND        ->  while
42.  COND        ->  until
```

**Removed:** rules 15, 18, 19, 22, 23, 25.
**Added:** rules 43, 44, 45, 46, 47, 48.

---

## 5. Counts

| | Given grammar | Transformed |
| --- | --- | --- |
| Productions | 43 | 43 |
| Non-terminals | 16 | 16 |
| Nullable non-terminals | 4 | **5** |

Six productions out, six in, and two non-terminals out (`ASSIGN`, `CALL`) with
two in (`INSTR_TAIL`, `TERM_TAIL`), so the totals are unchanged. That symmetry
is a coincidence, not a check, so don't read anything into it.

The one number that genuinely changes is nullable: `TERM_TAIL` joins `V_DECL`,
`F_DECL`, `ALGO` and `INPUT`. That single new `ε` production is where all of the
risk in this transformation sits, which is why step 5 checks it specifically.

---

## 6. A naming note

`INSTR_TAIL` and `TERM_TAIL` follow the usual `<NT>_TAIL` convention. You could
instead name them for what they reconstruct, something like `ASSIGN_OR_CALL` and
`CALL_SUFFIX`, which makes the tree mapping more self-documenting.

Structurally it makes no difference at all. Pick one as a team and use it in
both the report and the code, so nobody is reading two names for one thing.

---

## 7. Worked traces

Sanity checks against the new rules. Run these by hand before trusting the
transformation.

### Assignment: `#sum = add ( #a 5 ) ;`

```text
INSTR        lookahead #sum   -> 43   UDN INSTR_TAIL
  match #sum
  INSTR_TAIL lookahead =      -> 44   = TERM
    match =
    TERM     lookahead add    -> 27   add ( TERM TERM )
      match add, match (
      TERM   lookahead #a     -> 46   UDN TERM_TAIL
        match #a
        TERM_TAIL lookahead 5 -> 47   epsilon
      TERM   lookahead 5      -> 24   NUM
      match )
```

Note the `TERM_TAIL -> ε` decision on lookahead `5`. `NUM` is in FOLLOW(TERM),
and it is not `(`, so the empty production is taken. Correct.

### Call as a statement: `#f ( #a ) ;`

```text
INSTR        lookahead #f     -> 43   UDN INSTR_TAIL
  match #f
  INSTR_TAIL lookahead (      -> 45   ( INPUT )
    match (
    INPUT    lookahead #a     -> 21   TERM INPUT
      TERM   lookahead #a     -> 46   UDN TERM_TAIL
        match #a
        TERM_TAIL lookahead ) -> 47   epsilon
      INPUT  lookahead )      -> 20   epsilon
    match )
```

The same first two tokens, `#f` then a paren rather than an equals, and the
parser takes a completely different path. That is exactly the decision that was
impossible before.

### Nested call inside an expression: `#g ( #f ( 3 ) )`

```text
TERM         lookahead #g     -> 46   UDN TERM_TAIL
  match #g
  TERM_TAIL  lookahead (      -> 48   ( INPUT )
    match (
    INPUT    lookahead #f     -> 21   TERM INPUT
      TERM   lookahead #f     -> 46   UDN TERM_TAIL
        match #f
        TERM_TAIL lookahead ( -> 48   ( INPUT )
          match (
          INPUT lookahead 3   -> 21   TERM INPUT
            TERM lookahead 3  -> 24   NUM
            INPUT lookahead ) -> 20   epsilon
          match )
      INPUT  lookahead )      -> 20   epsilon
    match )
```

`TERM_TAIL` correctly takes `ε` in one place and `( INPUT )` in another, purely
on the current token.

---

## 8. What step 5 must verify

Step 4 creates exactly two new proof obligations. Everything else is inherited.

**Obligation 1, `INSTR_TAIL` is deterministic.**

```text
FIRST(= TERM)     = { = }
FIRST(( INPUT ))  = { ( }
```

Disjoint, and `INSTR_TAIL` is not nullable, so no FOLLOW check is needed.

**Obligation 2, `TERM_TAIL` is deterministic.** Because rule 47 is nullable, the
rule is FIRST of the non-empty alternative must not meet FOLLOW of the
non-terminal:

```text
FIRST(( INPUT ))     = { ( }
FOLLOW(TERM_TAIL)    = FOLLOW(TERM)
```

so the whole transformation hinges on `(` not being in FOLLOW(TERM). Step 2
established that it is not, because every parenthesised construct in SPL is
introduced by a keyword and never by a bare `(`.

**Why the other FOLLOW sets are unaffected.** The two places where a removed
rule contributed to a FOLLOW set are both replaced by an equivalent:

| Old contribution | New contribution | Same result |
| --- | --- | --- |
| rule 22 put `TERM` at the end of `ASSIGN`, giving FOLLOW(ASSIGN) = `;` | rule 44 puts `TERM` at the end of `INSTR_TAIL`, giving FOLLOW(INSTR_TAIL) = FOLLOW(INSTR) = `;` | yes, `;` |
| rule 19 put `INPUT` before `)` | rules 45 and 48 both put `INPUT` before `)` | yes, `)` |

So step 5 only has to recompute the rows for `INSTR`, `INSTR_TAIL`, `TERM` and
`TERM_TAIL`. The other twelve rows should come out identical to `ll1-table.md`,
and if any of them changes, something in step 4 was applied too broadly.
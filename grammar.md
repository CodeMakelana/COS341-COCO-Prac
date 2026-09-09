# SPL Grammar from spec


> This file is the contract for `tree.xml`. Every non-terminal name that appears
> in a `contents` field of an inner node, and every terminal that appears in a
> leaf node, must come from this file. The LL(1)-transformed grammar we actually
> parse with lives in `grammar-ll1.md`.
>
> If I messed up something here PLS flag it.
---

## 1. Lexical categories (terminals)

Three token classes are defined by regular expression. `ε` means "nothing".

### `NUM`

```
0_|
(-|ε)0.(digit)*(nonzero_digit)_|
(-|ε)(nonzero_digit)(digit)*.(digit)*(nonzero_digit)_|
(-|ε)(nonzero_digit)(digit)*_
```

where `digit = 0|1|2|3|4|5|6|7|8|9` and `nonzero = 1|2|3|4|5|6|7|8|9`.

In words: either the single digit `0`, or an optionally negative number with no
leading zeros and, if it has a fractional part, no trailing zero in it.

| Valid | Invalid |
| --- | --- |
| `0` | `00` |
| `42` | `007` |
| `-7` | `-0` |
| `0.25` | `0.250` |
| `-13.5` | `13.` |

### `USER-DEFINED-NAME`

```
# ( digit | lowercase )*
```

A `#` followed by zero or more digits and lowercase letters.

Valid: `#x`, `#total2`, `#a1b2`, `#` (the bare `#` is legal, the star allows zero
repetitions).

The leading `#` is what guarantees the spec's claim that there "cannot occur any
tokenisation-conflict between user-defined names and reserved keywords". No name
can ever collide with `print`, `while` or any other keyword.

### `STRING`

```
" ( , | . | : | - | ? | ! | digit | lowercase )* "
```

A double-quoted run of digits, lowercase letters and the punctuation characters
`, . : - ? !`. Note that a space is **not** in the character set.

Valid: `"hello"`, `"done: 12"`, `"why not?"`

---

## 2. Reserved keywords

```
void   num     print   nop     comment
if     then    else    while   until    do
not    and     or      eq      larger   lesser
mod    add     sub     mul     div      neg
return
```

## 3. Symbols

```
(  )  {  }  :  ;  =
```

## 4. The blank-space rule

Every token must end with a **blank space**, which is either:

- ASCII 32 (decimal), the space bar, or
- ASCII 13 (decimal), newline / return / enter

This is a deliberate simplification in the spec to avoid lexing ambiguities. It
means the scanner can split purely on whitespace and never has to decide where
one token ends and the next begins.

---

## 5. Context-free grammar

Productions are numbered for reference. Rule 0 is the spec's own name for the
start rule that attaches end-of-file. `$` is the end-of-file marker and `ε` is
the empty production.

`UDN` below is written in full as `USER-DEFINED-NAME` in the spec; the
abbreviation is used here only to keep lines readable.

```text
 0.  SPL_PROG  ->  P $

 1.  P         ->  V_DECL : F_DECL : ALGO

 2.  V_DECL    ->  ε
 3.  V_DECL    ->  USER-DEFINED-NAME V_DECL

 4.  F_DECL    ->  ε
 5.  F_DECL    ->  F_TYPE F_DECL

 6.  F_TYPE    ->  void USER-DEFINED-NAME ( V_DECL ) { P return }
 7.  F_TYPE    ->  num USER-DEFINED-NAME ( V_DECL ) { P return ( TERM ) }

 8.  ALGO      ->  ε
 9.  ALGO      ->  INSTR ; ALGO

10.  OUTP      ->  ( TERM )
11.  OUTP      ->  STRING

12.  INSTR     ->  print OUTP
13.  INSTR     ->  nop
14.  INSTR     ->  comment STRING
15.  INSTR     ->  ASSIGN
16.  INSTR     ->  BRANCH
17.  INSTR     ->  LOOP
18.  INSTR     ->  CALL

19.  CALL      ->  USER-DEFINED-NAME ( INPUT )

20.  INPUT     ->  ε
21.  INPUT     ->  TERM INPUT

22.  ASSIGN    ->  USER-DEFINED-NAME = TERM

23.  TERM      ->  USER-DEFINED-NAME
24.  TERM      ->  NUM
25.  TERM      ->  CALL
26.  TERM      ->  mod ( TERM TERM )
27.  TERM      ->  add ( TERM TERM )
28.  TERM      ->  sub ( TERM TERM )
29.  TERM      ->  mul ( TERM TERM )
30.  TERM      ->  div ( TERM TERM )
31.  TERM      ->  neg ( TERM )

32.  BRANCH    ->  if BOOL then { ALGO } else { ALGO }

33.  BOOL      ->  not ( BOOL )
34.  BOOL      ->  and ( BOOL BOOL )
35.  BOOL      ->  or ( BOOL BOOL )
36.  BOOL      ->  eq ( TERM TERM )
37.  BOOL      ->  larger ( TERM TERM )
38.  BOOL      ->  lesser ( TERM TERM )

39.  LOOP      ->  COND BOOL do { ALGO }
40.  LOOP      ->  do { ALGO } COND BOOL

41.  COND      ->  while
42.  COND      ->  until
```

**43 productions, 16 non-terminals.**

---

## 6. Non-terminal index

| Non-terminal | Rules | Nullable | One-line meaning |
| --- | --- | --- | --- |
| `SPL_PROG` | 0 | no | Start symbol, a program followed by EOF |
| `P` | 1 | no | Program body: variables, then functions, then code |
| `V_DECL` | 2, 3 | **yes** | Whitespace-separated list of variable names |
| `F_DECL` | 4, 5 | **yes** | List of function definitions |
| `F_TYPE` | 6, 7 | no | One function definition, `void` or `num` |
| `ALGO` | 8, 9 | **yes** | Semicolon-separated list of instructions |
| `OUTP` | 10, 11 | no | What `print` may print |
| `INSTR` | 12–18 | no | A single instruction |
| `CALL` | 19 | no | Function call, as statement or as value |
| `INPUT` | 20, 21 | **yes** | Argument list of a call, no separators |
| `ASSIGN` | 22 | no | Variable assignment |
| `TERM` | 23–31 | no | Numeric expression, prefix notation |
| `BRANCH` | 32 | no | if-then-else, the `else` is compulsory |
| `BOOL` | 33–38 | no | Boolean expression, prefix notation |
| `LOOP` | 39, 40 | no | Condition-first or condition-last loop |
| `COND` | 41, 42 | no | The keyword `while` or `until` |

---

## 7. Notes on reading the grammar

These are observations about the grammar as written, not changes to it.

- **`P` is recursive through functions.** Rules 6 and 7 put a whole `P` inside a
  function body, so a function has its own variable declarations, its own nested
  function declarations, and its own algorithm.
- **The `V_DECL` inside the parentheses of rules 6 and 7 is the parameter list.**
  A function's local variables come from the `V_DECL` of the nested `P` in its
  body. Both are nullable, so zero-parameter functions and functions with no
  locals are both legal.
- **All arithmetic and all boolean operators are prefix with explicit
  parentheses** (`add ( TERM TERM )`, not `TERM + TERM`). There is therefore no
  operator precedence or associativity to resolve anywhere in the grammar.
- **There is no boolean return type.** Rules 6 and 7 give only `void` and `num`.
  So `>=`, `<=` and `!=` must be written inline every time, for example `>=` as
  `not ( lesser ( #a #b ) )`. They cannot be wrapped in helper functions.
- **`comment STRING` is an instruction (rule 14).** Comments are part of the
  syntax and therefore appear as nodes in the syntax tree. They are not stripped
  by the scanner the way whitespace is.
- **`nop` (rule 13) exists because the `else` in rule 32 is compulsory.** It is
  how you write an empty else-branch.
- **`COND` is independent of the loop shape.** Rules 39 and 40 crossed with rules
  41 and 42 give four loop forms: while-first, until-first, while-last,
  until-last.
- **`CALL` is reachable from two places**, rule 18 (call as a statement) and rule
  25 (call as a value). This is the source of the grammar's LL(1) conflicts; see
  `grammar-ll1.md`.

---

## 8. What this file is not

- It is **not** the grammar we parse with. That is `grammar-ll1.md`.
- It is **not** LL(1). Rules 15/18 and rules 23/25 conflict on
  `USER-DEFINED-NAME`.
- It is **not** to be edited to make the parser easier to write.

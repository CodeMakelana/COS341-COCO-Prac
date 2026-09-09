# COS341 COCO Prac

This is the start of our project.

> PS, this is just me saying what I think :) I do stand to be corrected, so if you see something that is wrong, please let me know. I will try to fix it.

See [grammar.md](./grammar.md) for the grammar spec.
---

See [LL(1) grammar.md](./LL%281%29%20grammar.md) for the LL(1) grammar that the parser actually uses.
---

## Explanation of the grammar (what I see)

### The non-terminals

1. **SPL_PROG**: the whole program, i.e. the start symbol.

   `SPL_PROG -> P $` is literally just "Rule 0". The `$` is the end-of-file marker, so this rule just says "a program is a `P`, followed by the end of the file". Nothing deep here, it's just how you formally attach EOF to the grammar.

2. **P**: the "body" of the program, split into its three sections.

   `P -> V_DECL : F_DECL : ALGO` means every SPL program has exactly 3 parts, in this fixed order: first you declare your variables (`V_DECL`), then you declare your functions (`F_DECL`), then you write the actual algorithm/instructions (`ALGO`). The colons `:` are just separators between the sections. So the structure is basically "declare vars, then declare funcs, then run code" similar vibe to how C makes you declare things before `main()`.

3. **V_DECL**: variable declaration.

   `V_DECL -> USER-DEFINED-NAME V_DECL` means that a variable declaration can be followed by another variable declaration. Also it's high key recursive.
   `V_DECL -> ε` is the other rule, i.e. it's nullable you don't have to declare any variables at all. So `V_DECL` is really just "a list of names, one after another, until you stop" there's no comma or semicolon between them, just whitespace-separated names, and it ends when the parser can't match another `USER-DEFINED-NAME`.

4. **F_DECL**: function declaration(s).

   Same pattern as `V_DECL`: `F_DECL -> ε` (nullable, you can have zero functions) or `F_DECL -> F_TYPE F_DECL` (a function definition followed by more function declarations). So it's a list of function definitions, and each individual function definition's shape is described by `F_TYPE`.

5. **F_TYPE**: the actual shape/signature of one function definition. There's two versions depending on whether the function returns something or not:
   - `F_TYPE -> void USER-DEFINED-NAME ( V_DECL ) { P return }` is a void function: keyword `void`, then a name, then parentheses containing its local variable declarations (weirdly, this is where parameters/locals seem to live, not a separate parameter list), then curly braces containing a full `P` (so a function body is a mini nested program with its own var decls / func decls / algo) followed by a bare `return` with nothing after it.
   - `F_TYPE -> num USER-DEFINED-NAME ( V_DECL ) { P return ( TERM ) }` is basically the same but for functions that return a number: keyword `num` instead of `void`, and the `return` is followed by `( TERM )` so it returns the value of some `TERM` (an expression).

   Notably functions can be declared with zero parameters (`V_DECL` is nullable) and function bodies can contain their own nested function declarations, since `P` recurses into `F_DECL` again.

6. **ALGO**: a sequence of instructions, i.e. the actual "code" part.

   `ALGO -> ε` (nullable, an empty algorithm is legal) or `ALGO -> INSTR ; ALGO` (an instruction, then a semicolon, then more algorithm). So instructions are semicolon-separated, and it's recursive the same way `V_DECL`/`F_DECL` are.

7. **INSTR**: a single instruction/statement. It's basically one big menu of the different kinds of statements SPL supports:
   - `INSTR -> print OUTP` : print something out
   - `INSTR -> nop` : literally does nothing, the comment in the grammar says it's meant to be used for an empty else-branch of an if (since `BRANCH` requires both a then and an else block)
   - `INSTR -> comment STRING` : an in-code comment (interesting that comments are part of the grammar/syntax tree rather than being stripped out like whitespace)
   - `INSTR -> ASSIGN` : a variable assignment
   - `INSTR -> BRANCH` : an if-then-else
   - `INSTR -> LOOP` : a while/until loop
   - `INSTR -> CALL` : calling a function (as a statement, ignoring any return value)
8. **OUTP**: whatever `print` is allowed to print.

   `OUTP -> ( TERM )` or `OUTP -> STRING`, so you can print a parenthesised expression or a raw string literal. Nothing else.

9. **CALL**: a function call.

   `CALL -> USER-DEFINED-NAME ( INPUT )`, so it's just a name followed by parenthesised arguments. Note `CALL` shows up both as an `INSTR` (call as a statement) and as a `TERM` (call used inside an expression, since functions can return values) so the same non-terminal is reused for both cases.

10. **INPUT**: the argument list of a function call.

    Nullable again (`INPUT -> ε`, zero-argument calls are fine) or `INPUT -> TERM INPUT` (one argument expression followed by more arguments). Same recursive whitespace-separated-list pattern as `V_DECL` no commas between arguments, which feels a bit unusual coming from most other languages but is consistent with the rest of this grammar.

11. **ASSIGN**: a variable assignment.

    `ASSIGN -> USER-DEFINED-NAME = TERM`, so "name equals expression". Pretty standard, nothing fancy.

12. **TERM**: an expression, i.e. anything that evaluates to a value (a `NUM`). This is the biggest/busiest non-terminal:
    - `TERM -> USER-DEFINED-NAME` : a variable reference
    - `TERM -> NUM` : a number literal
    - `TERM -> CALL` : a function call used as a value
    - `TERM -> mod/add/sub/mul/div ( TERM TERM )` : the 5 binary arithmetic operators, all written in prefix/functional notation like `add(TERM TERM)` rather than infix like `TERM + TERM`
    - `TERM -> neg ( TERM )` : unary negation, the only unary arithmetic op

    All the arithmetic is prefix-style with explicit parens, so there's no need to worry about operator precedence or associativity when parsing the grammar disambiguates itself, which is presumably part of why it was designed this way.

13. **BRANCH**: an if-statement.

    `BRANCH -> if BOOL then { ALGO } else { ALGO }`. Only one form the else is compulsory (that's what `INSTR -> nop` is for, to fake an "empty" else). No `else if` chaining either; you'd have to nest a `BRANCH` inside the else-`ALGO` to get that effect.

14. **BOOL**: a boolean expression, used as the condition for `BRANCH` and `LOOP`. Same prefix-functional style as `TERM`:
    - `BOOL -> not ( BOOL )` : unary negation
    - `BOOL -> and/or ( BOOL BOOL )` : binary logical connectives
    - `BOOL -> eq/larger/lesser ( TERM TERM )` : comparisons between two `TERM`s (this is the only place `TERM` and `BOOL` actually connect to each other)

    Notice there's no `>=` or `<=` or `!=` we may have to build those out of `not`, `eq`, `larger`, `lesser` combined with `and`/`or`. So like we make our own functions.

15. **LOOP**: a loop, and it has two forms depending on whether the condition is checked before or after the body runs:
    - `LOOP -> COND BOOL do { ALGO }` : condition-first (like a normal while/until loop check, then maybe run)
    - `LOOP -> do { ALGO } COND BOOL` : condition-last (like a do-while loop: run once, then check)

    Which keyword (`while` vs `until`) is used is decided by `COND`, independently of which of these two shapes you pick, so you effectively get 4 combinations: while-first, until-first, while-last (do-while), until-last (do-until).

16. **COND**: just the keyword that decides the loop's flavour.

    `COND -> while` or `COND -> until`. `while` loops while the `BOOL` is true, `until` loops while the `BOOL` is false (i.e. until it becomes true) that's the usual reading of these two keywords, though the grammar itself doesn't say that (that'd be a semantics thing, not syntax).

## Parser to build

LL(1) with left factoring. This is because the grammar is not LL(1) and that we do not have left recursion, thus left factoring works. The grammar is not LL(1) because of the following:

Five rules are implicated, but there is only one root cause.

### The root cause, one rule

```text
CALL  ->  USER-DEFINED-NAME ( INPUT )
```

This is the only rule in the grammar where a `USER-DEFINED-NAME` starts something other than a plain name. Every conflict traces back to it. Delete it and the grammar is LL(1).

### First conflict

The two rules sitting in that cell:

```text
INSTR  ->  ASSIGN
INSTR  ->  CALL
```

They collide because of what those two nonterminals begin with:

```text
ASSIGN ->  USER-DEFINED-NAME = TERM        so FIRST(ASSIGN) = { UDN }
CALL   ->  USER-DEFINED-NAME ( INPUT )     so FIRST(CALL)   = { UDN }
```

Seeing `#x`, the parser cannot tell `#x = 5 ;` from `#x ( 5 ) ;`. The token that separates them, `=` or `(`, is one position too far ahead.

### Second conflict

```text
TERM   ->  USER-DEFINED-NAME
TERM   ->  CALL
```

Same collision, different host. Seeing `#x`, the parser cannot tell a variable being read from a function being called, again because `CALL` starts with `USER-DEFINED-NAME`.

### Summary

| Cell           | Rules in conflict                   | Blame                                              |
| -------------- | ------------------------------------ | --------------------------------------------------- |
| M[INSTR, UDN]  | `INSTR -> ASSIGN`, `INSTR -> CALL`  | `CALL -> UDN ( INPUT )` vs `ASSIGN -> UDN = TERM`  |
| M[TERM, UDN]   | `TERM -> UDN`, `TERM -> CALL`       | `CALL -> UDN ( INPUT )` vs `TERM -> UDN`           |

</content>

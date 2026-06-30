This is Python code. Apply Python-specific review criteria:

Mutability and Aliasing:
- Mutable default arguments in function definitions
- Shared mutable state across calls
- List/dict mutation during iteration

Exception Handling:
- Broad except clauses hiding errors
- Exception chaining with raise ... from
- Context manager usage (with statements)
- Resource cleanup guarantees

Async/Await:
- Coroutine lifecycle management
- Event loop blocking
- Async context manager correctness
- Task cancellation and timeout handling

Style and Structure:
- PEP 8 compliance
- Type hint usage and consistency
- Module organization and import patterns
- Duck typing vs isinstance checks

Common Pitfalls:
- Late binding closures in loops
- isinstance vs type() checks
- == vs is for None/boolean comparison
- Shallow vs deep copy confusion

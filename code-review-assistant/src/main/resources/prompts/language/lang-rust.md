This is Rust code. Apply Rust-specific review criteria:

Ownership and Borrowing:
- Borrow checker correctness
- Lifetime annotation clarity
- Interior mutability necessity (Cell, RefCell, Mutex)
- Clone vs Copy semantics
- Smart pointer usage (Box, Rc, Arc)

Error Handling:
- Result and Option ergonomics
- ? operator propagation
- Custom error type design
- panic vs error return tradeoffs

Concurrency:
- Send + Sync trait implementation safety
- Mutex and RwLock usage
- Channel ownership (mpsc, crossbeam)
- async/await and Future implementation

Idiomatic Rust:
- Pattern matching exhaustiveness
- Iterator combinator usage
- Trait bound organization
- Builder pattern vs constructor functions
- const and compile-time evaluation

Unsafe Code:
- Unsafe block justification
- Invariant documentation
- Safety preconditions and postconditions
- Pointer arithmetic validation

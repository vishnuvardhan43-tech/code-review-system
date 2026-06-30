This is Go code. Apply Go-specific review criteria:

Error Handling:
- Error return value checking (never ignore)
- Error wrapping with %w and errors.Is/As
- Sentinel error vs error type patterns
- Panic recovery appropriateness

Concurrency:
- Goroutine lifecycle management
- Channel direction and ownership
- sync.WaitGroup, mutex, atomic usage
- Context propagation and cancellation
- Race condition prevention

Idiomatic Go:
- Effective Go conventions
- Interface satisfaction (implicit)
- Receiver type choice (value vs pointer)
- Package organization and naming
- Zero-value initialization
- Composition over inheritance

Performance:
- Escape analysis implications
- Slice and map memory management
- String concatenation vs strings.Builder
- defer performance considerations

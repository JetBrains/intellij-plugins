describe('sum', () => {
  // The IDE deletes the old coverage reports a moment after the run starts.
  // The delay keeps the report of this run out of that deletion.
  beforeAll((done) => setTimeout(done, 1000));

  it('adds two numbers', () => {
    expect(sum(1, 2)).toBe(3);
  });
});

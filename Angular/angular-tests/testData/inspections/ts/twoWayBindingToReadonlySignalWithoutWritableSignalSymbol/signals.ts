declare const SIGNAL: unique symbol;

export type Signal<T> = (() => T) & {
  [SIGNAL]: unknown;
};

export interface WritableSignal<T> extends Signal<T> {
  set(value: T): void;
  update(updateFn: (value: T) => T): void;
}

export declare function signal<T>(initialValue: T): WritableSignal<T>;
export declare function computed<T>(computation: () => T): Signal<T>;

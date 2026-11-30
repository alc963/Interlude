const callbacks: ((key: string, value: string|null) => void)[] = [];
export function local_storage_listen(callback: typeof callbacks[0]): () => void {
    callbacks.push(callback);
    return () => {
        const index = callbacks.indexOf(callback);
        if (index !== -1) callbacks.splice(index, 1);
    };
}
export function local_storage_get(key: string): string|null {
    return localStorage.getItem(key);
}
export function local_storage_set(key: string, value: string){
    if (localStorage.getItem(key) === value) return;
    localStorage.setItem(key, value);
    callbacks.forEach(c => c(key, value));
}
export function local_storage_remove(key: string){
    if (localStorage.getItem(key) === null) return;
    localStorage.removeItem(key);
    callbacks.forEach(c => c(key, null));
}
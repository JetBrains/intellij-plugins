<script setup lang='ts'>
import FooBar from "./Foo.vue";
import {Checker} from "./checker"

defineProps({
    title: String,
    foo: String
})
</script>

<template>
    
        {{ Checker.state() }}
</template>
<script setup lang='ts'>
import {Checker} from "./checker"
import {Other} from "./other"
</script>

<template>
    <div><selection><span>{{ Checker.state() }}</span></selection>
        <span>{{ Other.state() }}</span></div>
</template>
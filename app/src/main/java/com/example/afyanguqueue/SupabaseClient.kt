package com.example.afyanguqueue



import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime

val supabase = createSupabaseClient(
    supabaseUrl = "https://btzdqrbdruzqhrvvvjem.supabase.co",
    supabaseKey = "sb_publishable_lAFVqm92mBBxQJ1JBfYvjA_urC8D3y9"
) {
    install(Auth)
    install(Postgrest)
    install(Realtime)
}
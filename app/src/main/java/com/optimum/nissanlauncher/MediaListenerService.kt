package com.optimum.nissanlauncher

import android.service.notification.NotificationListenerService

/**
 * Service vide : sa seule présence (une fois l'accès aux notifications accordé)
 * autorise le launcher à lire la musique en cours via MediaSessionManager.
 */
class MediaListenerService : NotificationListenerService()

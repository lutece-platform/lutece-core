/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.portal.service.cache;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.init.StartupState;

/**
 * Period of the refresh of the cache and plugin status: no refresh thread after a failed startup (LUT-36243)
 */
public class Lutece107CacheManagerStatusRefreshTest
{
    private static final String EHCACHE = "org.ehcache.jsr107.EhcacheCachingProvider";
    private static final String HAZELCAST = "com.hazelcast.cache.HazelcastCachingProvider";

    @Test
    public void testStarted( )
    {
        assertEquals( 0, Lutece107CacheManager.getStatusRefreshSeconds( EHCACHE, null, StartupState.STARTED ) );
        assertEquals( 30, Lutece107CacheManager.getStatusRefreshSeconds( HAZELCAST, null, StartupState.STARTED ) );
        assertEquals( 10, Lutece107CacheManager.getStatusRefreshSeconds( EHCACHE, 10, StartupState.STARTED ) );
        assertEquals( 0, Lutece107CacheManager.getStatusRefreshSeconds( HAZELCAST, 0, StartupState.STARTED ) );
        // during the startup (the cache manager is created after the database is reachable)
        assertEquals( 30, Lutece107CacheManager.getStatusRefreshSeconds( HAZELCAST, null, StartupState.STARTING ) );
    }

    @Test
    public void testFailed( )
    {
        assertEquals( 0, Lutece107CacheManager.getStatusRefreshSeconds( HAZELCAST, null, StartupState.FAILED ) );
        assertEquals( 0, Lutece107CacheManager.getStatusRefreshSeconds( HAZELCAST, 10, StartupState.FAILED ) );
        assertEquals( 0, Lutece107CacheManager.getStatusRefreshSeconds( EHCACHE, 10, StartupState.FAILED ) );
    }
}

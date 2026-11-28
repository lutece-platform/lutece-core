/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.portal.service.admin;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.cache.AbstractCacheableService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.spi.CDI;

/**
 * Fingerprint of the credentials of each administrator, compared on each back office request with the one taken at the login: a session
 * ends when the password changed or the account was removed after its login. The cache only spares the database: a missing entry (cache
 * disabled, evicted, another instance) is read again from the database.
 */
@ApplicationScoped
public class AdminUserCredentialsService extends AbstractCacheableService<String, String>
{
    private static final String CACHE_NAME = "core.adminUserCredentialsService";
    private static final String KEY_PREFIX = "core.admin.credentials.";
    private static final String ACCOUNT_WITHOUT_PASSWORD = "account";

    @PostConstruct
    public void init( )
    {
        initCache( CACHE_NAME, String.class, String.class );
    }

    @Override
    public String getName( )
    {
        return CACHE_NAME;
    }

    /**
     * @return the service (static callers: Home, filters)
     */
    public static AdminUserCredentialsService instance( )
    {
        return CDI.current( ).select( AdminUserCredentialsService.class ).get( );
    }

    /**
     * Gives the fingerprint of the credentials of an administrator: a hash of the stored password with the default authentication module, a
     * constant for the other modules
     *
     * @param nUserId
     *            the user id
     * @return the fingerprint, or null if the account does not exist any more
     */
    public String getFingerprint( int nUserId )
    {
        String strKey = KEY_PREFIX + nUserId;
        String strFingerprint = get( strKey );

        if ( strFingerprint == null )
        {
            strFingerprint = readFingerprint( nUserId );

            if ( strFingerprint != null )
            {
                put( strKey, strFingerprint );
            }
        }

        return strFingerprint;
    }

    /**
     * Forgets the fingerprint of an administrator whose password changed or whose account was removed
     *
     * @param nUserId
     *            the user id
     */
    public void invalidate( int nUserId )
    {
        remove( KEY_PREFIX + nUserId );
    }

    private static String readFingerprint( int nUserId )
    {
        String strStored = AdminUserHome.findStoredPassword( nUserId );

        if ( strStored == null )
        {
            return null;
        }

        if ( !AdminAuthenticationService.getInstance( ).isDefaultModuleUsed( ) || strStored.isEmpty( ) )
        {
            return ACCOUNT_WITHOUT_PASSWORD;
        }

        try
        {
            byte [ ] digest = MessageDigest.getInstance( "SHA-256" ).digest( strStored.getBytes( StandardCharsets.UTF_8 ) );
            return HexFormat.of( ).formatHex( digest );
        }
        catch( NoSuchAlgorithmException e )
        {
            throw new IllegalStateException( e );
        }
    }
}

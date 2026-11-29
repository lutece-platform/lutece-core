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

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.Collections;
import java.util.HexFormat;
import java.util.TreeSet;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome;
import fr.paris.lutece.portal.service.cache.AbstractCacheableService;
import fr.paris.lutece.util.ReferenceItem;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.spi.CDI;

/**
 * Credentials and authorizations of each administrator, compared on each back office request with what the session holds: a session ends
 * when, after its login, the account was removed, its password, status or level changed, or a right, a role or a workgroup the session holds
 * was withdrawn. An addition does not end the session (it is taken at the next login). The cache only spares the database: a missing entry
 * (cache disabled, evicted, another instance) is read again from the database, and every change of these values through the Home classes
 * invalidates the entry.
 */
@ApplicationScoped
public class AdminUserCredentialsService extends AbstractCacheableService<String, AdminUserCredentialsService.Credentials>
{
    private static final String CACHE_NAME = "core.adminUserCredentialsService";
    private static final String KEY_PREFIX = "core.admin.credentials.";
    private static final String ACCOUNT_WITHOUT_PASSWORD = "account";
    // the administrator of the back office request running in the current thread, and his credentials read just after this request changed
    // his own account (null if it did not)
    private static final ThreadLocal<Integer> CURRENT_USER = new ThreadLocal<>( );
    private static final ThreadLocal<Credentials> OWN_CHANGE = new ThreadLocal<>( );

    /**
     * Credentials of an administrator: a hash of the stored password (with the default authentication module only), the status and the
     * level, and the sets of his rights, roles and workgroups
     *
     * @param account
     *            the hash of the password, the status and the level
     * @param rights
     *            the codes of the rights
     * @param roles
     *            the keys of the roles
     * @param workgroups
     *            the keys of the workgroups
     */
    public record Credentials( String account, TreeSet<String> rights, TreeSet<String> roles, TreeSet<String> workgroups ) implements Serializable
    {
        /**
         * Tells whether a session still holds only what the account has: the rights, roles and workgroups loaded at its login
         *
         * @param user
         *            the administrator of the session
         * @return true if nothing the session holds was withdrawn
         */
        public boolean covers( AdminUser user )
        {
            return rights.containsAll( user.getRights( ).keySet( ) ) && roles.containsAll( user.getUserRoles( ).keySet( ) )
                    && workgroups.containsAll( workgroupsOf( user ) );
        }

        /**
         * Keeps in the session only what the account still has (the administrator withdrew from his own account a right, a role or a
         * workgroup)
         *
         * @param user
         *            the administrator of the session
         */
        public void restrict( AdminUser user )
        {
            user.getRights( ).keySet( ).retainAll( rights );
            user.getUserRoles( ).keySet( ).retainAll( roles );

            if ( user.getUserWorkgroups( ) != null )
            {
                // a modifiable list: the back office adds to it the workgroup the administrator creates
                user.setUserWorkgroups( user.getUserWorkgroups( ).stream( ).filter( workgroups::contains )
                        .collect( java.util.stream.Collectors.toCollection( java.util.ArrayList::new ) ) );
            }
        }

        private static Collection<String> workgroupsOf( AdminUser user )
        {
            return ( user.getUserWorkgroups( ) == null ) ? Collections.emptyList( ) : user.getUserWorkgroups( );
        }
    }

    @PostConstruct
    public void init( )
    {
        initCache( CACHE_NAME, String.class, Credentials.class );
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
     * Gives the credentials of an administrator
     *
     * @param nUserId
     *            the user id
     * @return the credentials, or null if the account does not exist any more
     */
    public Credentials getCredentials( int nUserId )
    {
        String strKey = KEY_PREFIX + nUserId;
        Credentials credentials = get( strKey );

        if ( credentials == null )
        {
            credentials = readCredentials( nUserId );

            if ( credentials != null )
            {
                put( strKey, credentials );
            }
        }

        return credentials;
    }

    /**
     * Forgets the credentials of all the administrators (a right, a role or a workgroup was removed or renamed)
     */
    public void invalidateAll( )
    {
        resetCache( );
        markIfOwnAccount( null );
    }

    /**
     * Forgets the credentials of an administrator whose account, password, status, level, rights, roles or workgroups changed
     *
     * @param nUserId
     *            the user id
     */
    public void invalidate( int nUserId )
    {
        remove( KEY_PREFIX + nUserId );
        markIfOwnAccount( nUserId );
    }

    /**
     * Records the administrator of the back office request running in the current thread (authentication filter)
     *
     * @param nUserId
     *            the user id
     */
    public static void beginRequest( int nUserId )
    {
        CURRENT_USER.set( nUserId );
        OWN_CHANGE.remove( );
    }

    /**
     * @return the credentials of the administrator of the request running in the current thread, read just after this request changed his
     *         own account, or null if it did not
     */
    public static Credentials getOwnChange( )
    {
        return OWN_CHANGE.get( );
    }

    /**
     * Forgets the administrator of the request running in the current thread
     */
    public static void endRequest( )
    {
        CURRENT_USER.remove( );
        OWN_CHANGE.remove( );
    }

    /**
     * An administrator who changes his own account (e.g. creating a workgroup adds him to it, changing his password) keeps the session of
     * the request: its credentials are read at once, and the authentication filter gives them to the session at the end of the request
     *
     * @param nUserId
     *            the changed user, or null for a change of all the users
     */
    private static void markIfOwnAccount( Integer nUserId )
    {
        Integer nCurrent = CURRENT_USER.get( );

        if ( ( nCurrent != null ) && ( ( nUserId == null ) || nCurrent.equals( nUserId ) ) )
        {
            OWN_CHANGE.set( readCredentials( nCurrent ) );
        }
    }

    private static Credentials readCredentials( int nUserId )
    {
        String strStored = AdminUserHome.findStoredPassword( nUserId );

        if ( strStored == null )
        {
            return null;
        }

        AdminUser user = AdminUserHome.findByPrimaryKey( nUserId );

        if ( user == null )
        {
            return null;
        }

        StringBuilder sbValues = new StringBuilder( );
        boolean bPassword = AdminAuthenticationService.getInstance( ).isDefaultModuleUsed( ) && !strStored.isEmpty( );
        sbValues.append( bPassword ? strStored : ACCOUNT_WITHOUT_PASSWORD );
        sbValues.append( "\nstatus=" ).append( user.getStatus( ) );
        sbValues.append( "\nlevel=" ).append( user.getUserLevel( ) );
        TreeSet<String> setWorkgroups = new TreeSet<>( );

        for ( ReferenceItem workgroup : AdminWorkgroupHome.getUserWorkgroups( user ) )
        {
            setWorkgroups.add( workgroup.getCode( ) );
        }

        return new Credentials( hash( sbValues.toString( ) ), new TreeSet<>( AdminUserHome.getRightsListForUser( nUserId ).keySet( ) ),
                new TreeSet<>( AdminUserHome.getRolesListForUser( nUserId ).keySet( ) ), setWorkgroups );
    }

    private static String hash( String strValues )
    {
        try
        {
            byte [ ] digest = MessageDigest.getInstance( "SHA-256" ).digest( strValues.getBytes( StandardCharsets.UTF_8 ) );
            return HexFormat.of( ).formatHex( digest );
        }
        catch( NoSuchAlgorithmException e )
        {
            throw new IllegalStateException( e );
        }
    }
}

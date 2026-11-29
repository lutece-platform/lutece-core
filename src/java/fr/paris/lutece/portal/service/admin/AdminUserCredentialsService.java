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

import java.util.TreeSet;
import java.util.Set;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.business.workgroup.AdminWorkgroupHome;
import fr.paris.lutece.util.ReferenceItem;
import fr.paris.lutece.portal.service.cache.AbstractCacheableService;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.spi.CDI;

/**
 * Fingerprint of the credentials and of the authorizations of each administrator, compared on each back office request with the one taken
 * at the login: a session ends when, after its login, the account was removed or its password, status, level, rights, roles or workgroups
 * changed. The cache only spares the database: a missing entry (cache disabled, evicted, another instance) is read again from the database,
 * and every change of these values through the Home classes invalidates the entry.
 */
@ApplicationScoped
public class AdminUserCredentialsService extends AbstractCacheableService<String, String>
{
    private static final String CACHE_NAME = "core.adminUserCredentialsService";
    private static final String KEY_PREFIX = "core.admin.credentials.";
    private static final String ACCOUNT_WITHOUT_PASSWORD = "account";
    // the administrator of the back office request running in the current thread, and whether this request changed his own account
    private static final ThreadLocal<Integer> CURRENT_USER = new ThreadLocal<>( );
    private static final ThreadLocal<Boolean> OWN_ACCOUNT_CHANGED = new ThreadLocal<>( );
    private static final ThreadLocal<Boolean> OWN_PASSWORD_CHANGED = new ThreadLocal<>( );
    // the fingerprint the session of the current request holds, moved forward by each own change of the request
    private static final ThreadLocal<String> SESSION_FINGERPRINT = new ThreadLocal<>( );
    private static final int MAX_RECORDED_TRANSITIONS = 10000;
    // own transitions of the fingerprints (former -> new ones), in memory whatever the state of the cache, bounded (the oldest are
    // forgotten). Several sessions of an account may change it at the same time from the same fingerprint: each former fingerprint keeps all
    // its successors.
    // the last fingerprint each account reached by an own change: two sessions changing the account at the same time from the same
    // fingerprint both lead to the latest one
    private final java.util.Map<Integer, String> _mapLastOwnFingerprint = new java.util.concurrent.ConcurrentHashMap<>( );
    private final java.util.Map<String, java.util.Set<String>> _mapTransitions = new java.util.LinkedHashMap<>( 16, 0.75f, false )
    {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry( java.util.Map.Entry<String, java.util.Set<String>> eldest )
        {
            return size( ) > MAX_RECORDED_TRANSITIONS;
        }
    };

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
     * Gives the fingerprint of an administrator: a hash of the stored password (with the default authentication module only), the status,
     * the level, the rights, the roles and the workgroups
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
     * Forgets the fingerprints of all the administrators (a right, a role or a workgroup was removed or renamed)
     */
    public void invalidateAll( )
    {
        resetCache( );
        markIfOwnAccount( null );
    }

    /**
     * Records the administrator of the back office request running in the current thread (authentication filter)
     *
     * @param nUserId
     *            the user id
     */
    public static void beginRequest( int nUserId, String strSessionFingerprint )
    {
        CURRENT_USER.set( nUserId );
        OWN_ACCOUNT_CHANGED.remove( );
        OWN_PASSWORD_CHANGED.remove( );
        if ( strSessionFingerprint != null )
        {
            SESSION_FINGERPRINT.set( strSessionFingerprint );
        }
        else
        {
            SESSION_FINGERPRINT.remove( );
        }
    }

    /**
     * Records that the password of an account changed (or the account was removed): when the administrator of the current request changes
     * his own password, his other sessions still end (a stolen session does not survive a change of the password)
     *
     * @param nUserId
     *            the user id
     */
    public static void markPasswordChanged( int nUserId )
    {
        Integer nCurrent = CURRENT_USER.get( );

        if ( ( nCurrent != null ) && nCurrent.equals( nUserId ) )
        {
            OWN_PASSWORD_CHANGED.set( Boolean.TRUE );
        }
    }

    /**
     * @return true if the request running in the current thread changed the password of its own administrator
     */
    public static boolean isOwnPasswordChanged( )
    {
        return Boolean.TRUE.equals( OWN_PASSWORD_CHANGED.get( ) );
    }

    /**
     * Records that an administrator changed his own account (not his password): his other sessions, holding the former fingerprint, accept the
     * new one. Kept in the memory of this instance only: on another instance the other sessions end (safe side).
     *
     * @param strFormer
     *            the fingerprint before the change
     * @param strNew
     *            the fingerprint after the change
     */
    public void recordOwnTransition( String strFormer, String strNew )
    {
        if ( ( strFormer != null ) && ( strNew != null ) && !strFormer.equals( strNew ) )
        {
            synchronized( _mapTransitions )
            {
                _mapTransitions.computeIfAbsent( strFormer, k -> new java.util.HashSet<>( ) ).add( strNew );
            }
        }
    }

    /**
     * Records an own change of an account made by a session holding a fingerprint
     *
     * @param nUserId
     *            the account
     * @param strFormer
     *            the fingerprint of the session before the change
     * @param strNew
     *            the fingerprint after the change
     */
    void recordOwnChange( int nUserId, String strFormer, String strNew )
    {
        if ( strNew == null )
        {
            return;
        }

        recordOwnTransition( strFormer, strNew );

        // another session of the account changed it at the same time from the same fingerprint: its result leads here too, but only if it is
        // on the same chain of own changes (a fingerprint left before a change by another administrator is never revived)
        String strLast = _mapLastOwnFingerprint.get( nUserId );

        if ( ( strLast != null ) && !strLast.equals( strFormer ) && !strLast.equals( strNew ) && isOwnTransition( strFormer, strLast ) )
        {
            recordOwnTransition( strLast, strNew );
        }

        _mapLastOwnFingerprint.put( nUserId, strNew );
        SESSION_FINGERPRINT.set( strNew );
    }

    /**
     * Tells whether a session holding a fingerprint may take the current one: the account went from one to the other only through changes of
     * its own administrator (recorded transitions)
     *
     * @param strFrom
     *            the fingerprint of the session
     * @param strTo
     *            the current fingerprint
     * @return true if a chain of own transitions leads from one to the other
     */
    public boolean isOwnTransition( String strFrom, String strTo )
    {
        // a session may be many changes behind (another session of the account busy elsewhere): the whole chain is followed, a fingerprint
        // met again (leaving the workgroup just joined) stops it
        java.util.Set<String> setVisited = new java.util.HashSet<>( );
        java.util.Deque<String> queue = new java.util.ArrayDeque<>( );
        queue.add( strFrom );
        setVisited.add( strFrom );

        while ( !queue.isEmpty( ) )
        {
            java.util.Set<String> setNext;

            synchronized( _mapTransitions )
            {
                java.util.Set<String> setSuccessors = _mapTransitions.get( queue.poll( ) );
                setNext = ( setSuccessors == null ) ? java.util.Collections.emptySet( ) : new java.util.HashSet<>( setSuccessors );
            }

            for ( String strNext : setNext )
            {
                if ( strTo.equals( strNext ) )
                {
                    return true;
                }

                if ( setVisited.add( strNext ) )
                {
                    queue.add( strNext );
                }
            }
        }

        return false;
    }

    /**
     * @return true if the back office request running in the current thread changed the account of its own administrator
     */
    public static boolean isOwnAccountChanged( )
    {
        return Boolean.TRUE.equals( OWN_ACCOUNT_CHANGED.get( ) );
    }

    /**
     * Forgets the administrator of the request running in the current thread
     */
    public static void endRequest( )
    {
        CURRENT_USER.remove( );
        OWN_ACCOUNT_CHANGED.remove( );
        OWN_PASSWORD_CHANGED.remove( );
        SESSION_FINGERPRINT.remove( );
    }

    /**
     * An administrator who changes his own account (e.g. creating a workgroup adds him to it) keeps his session: the request records it, and
     * the authentication filter takes the new fingerprint at its end. A change made by another administrator ends the session.
     *
     * @param nUserId
     *            the changed user, or null for a change of all the users
     */
    private static void markIfOwnAccount( Integer nUserId )
    {
        Integer nCurrent = CURRENT_USER.get( );

        if ( ( nCurrent != null ) && ( ( nUserId == null ) || nCurrent.equals( nUserId ) ) )
        {
            OWN_ACCOUNT_CHANGED.set( Boolean.TRUE );

            // the transition is recorded at once, not at the end of the request: the other sessions of the account may send a request in
            // the meantime. Not for a change of the password (the other sessions end).
            String strFormer = SESSION_FINGERPRINT.get( );

            if ( ( strFormer != null ) && !isOwnPasswordChanged( ) )
            {
                instance( ).recordOwnChange( nCurrent, strFormer, readFingerprint( nCurrent ) );
            }
        }
    }

    /**
     * Forgets the fingerprint of an administrator whose account, password, status, level, rights, roles or workgroups changed
     *
     * @param nUserId
     *            the user id
     */
    public void invalidate( int nUserId )
    {
        remove( KEY_PREFIX + nUserId );
        markIfOwnAccount( nUserId );
    }

    private static String readFingerprint( int nUserId )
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
        sbValues.append( "\nrights=" ).append( new TreeSet<>( AdminUserHome.getRightsListForUser( nUserId ).keySet( ) ) );
        sbValues.append( "\nroles=" ).append( new TreeSet<>( AdminUserHome.getRolesListForUser( nUserId ).keySet( ) ) );
        Set<String> setWorkgroups = new TreeSet<>( );

        for ( ReferenceItem workgroup : AdminWorkgroupHome.getUserWorkgroups( user ) )
        {
            setWorkgroups.add( workgroup.getCode( ) );
        }

        sbValues.append( "\nworkgroups=" ).append( setWorkgroups );

        try
        {
            byte [ ] digest = MessageDigest.getInstance( "SHA-256" ).digest( sbValues.toString( ).getBytes( StandardCharsets.UTF_8 ) );
            return HexFormat.of( ).formatHex( digest );
        }
        catch( NoSuchAlgorithmException e )
        {
            throw new IllegalStateException( e );
        }
    }
}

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
package fr.paris.lutece.portal.business.user;

import java.util.ArrayList;
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import fr.paris.lutece.util.sql.DAOUtil;

/**
 * Finds the administrator of an access code. On PostgreSQL the access codes are compared without case (collation lutece_ci, as the default
 * collations of MariaDB/MySQL do), and the access code has no unique constraint: several users can match an access code. The user whose stored
 * access code is exactly the given one is chosen; otherwise the only user that matches; otherwise none, as the access code does not designate one
 * user. Every lookup of an administrator by its access code goes through this resolution, the data of the user being then read by its identifier.
 */
public final class AdminUserAccessCodeResolver
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog ACCESS_CODE_WARNINGS = new RepeatedErrorLog( LOGGER );
    private static final String SQL_QUERY_SELECT_USERS_FOR_ACCESS_CODE = "SELECT id_user, access_code FROM core_admin_user WHERE access_code = ? ";

    /**
     * Private constructor
     */
    private AdminUserAccessCodeResolver( )
    {
    }

    /**
     * Find the identifier of the administrator of an access code. When several users match it and none can be chosen, a warning gives their number,
     * without the access code.
     *
     * @param strAccessCode
     *            the access code
     * @return the identifier of the user, or -1 if no user or several users without an exact match have this access code
     */
    public static int findUserId( String strAccessCode )
    {
        if ( strAccessCode == null )
        {
            return -1;
        }

        List<Integer> listIds = new ArrayList<>( );
        List<String> listAccessCodes = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_USERS_FOR_ACCESS_CODE ) )
        {
            daoUtil.setString( 1, strAccessCode );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                listIds.add( daoUtil.getInt( 1 ) );
                listAccessCodes.add( daoUtil.getString( 2 ) );
            }
        }

        int nIdUser = resolve( strAccessCode, listIds, listAccessCodes );

        if ( ( nIdUser == -1 ) && ( listIds.size( ) > 1 ) )
        {
            ACCESS_CODE_WARNINGS.warnWithoutException( "accessCodeOfSeveralUsers", listIds.size( )
                    + " administrators have the same access code, or access codes that differ only by case: none of them is found with it."
                    + " Give them different access codes in core_admin_user." );
        }

        return nIdUser;
    }

    /**
     * Choose the user of an access code among the users that match it
     *
     * @param strAccessCode
     *            the access code
     * @param listIds
     *            the identifiers of the users that match it
     * @param listAccessCodes
     *            their stored access codes, in the same order
     * @return the identifier of the user whose access code is exactly the given one if there is exactly one, otherwise of the only user of the
     *         lists, otherwise -1
     */
    static int resolve( String strAccessCode, List<Integer> listIds, List<String> listAccessCodes )
    {
        int nExactMatch = -1;
        int nExactMatches = 0;

        for ( int i = 0; i < listIds.size( ); i++ )
        {
            if ( strAccessCode.equals( listAccessCodes.get( i ) ) )
            {
                nExactMatch = listIds.get( i );
                nExactMatches++;
            }
        }

        if ( nExactMatches == 1 )
        {
            return nExactMatch;
        }

        if ( ( nExactMatches == 0 ) && ( listIds.size( ) == 1 ) )
        {
            return listIds.get( 0 );
        }

        return -1;
    }
}

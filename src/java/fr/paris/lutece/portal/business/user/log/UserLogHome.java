/*
 * Copyright (c) 2002-2022, City of Paris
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
package fr.paris.lutece.portal.business.user.log;

import jakarta.enterprise.inject.spi.CDI;

/**
 * This class provides instances management methods (create, find, ...) for UserLog objects
 */
public final class UserLogHome
{
    // Static variable pointed at the DAO instance
    private static IUserLogDAO _dao = CDI.current().select( IUserLogDAO.class ).get( );

    /**
     * Creates a new UserLogHome object.
     */
    private UserLogHome( )
    {
    }

    // ///////////////////////////////////////////////////////////////////////////
    // Connections logs

    /**
     * Insert a new record in the table of connections
     * 
     * @param userLog
     *            the UserLog object
     */
    public static void addUserLog( UserLog userLog )
    {
        _dao.insertLog( userLog );
    }

    /**
     * Calculate the number of connections with a given ip_address by a determinate time
     * 
     * @param userLog
     *            the UserLog object
     * @param nIntervalMinutes
     *            The number of minutes of properties file
     * @return int the count of errors of login
     */
    public static int getLoginErrors( UserLog userLog, int nIntervalMinutes )
    {
        return _dao.selectLoginErrors( userLog, nIntervalMinutes );
    }

    /**
     * Calculate the number of failed connections with a given access code during the last minutes, whatever the ip address
     * 
     * @param userLog
     *            the UserLog object, holding the access code
     * @param nIntervalMinutes
     *            The number of minutes
     * @return the number of failed connections
     */
    public static int getLoginErrorsByAccessCode( UserLog userLog, int nIntervalMinutes )
    {
        return _dao.selectLoginErrorsByAccessCode( userLog, nIntervalMinutes );
    }

    /**
     * Counts the failures of an access code from an address during the last minutes
     *
     * @param userLog
     *            the access code and the address
     * @param nIntervalMinutes
     *            the interval
     * @return the number of failures
     */
    public static int getLoginErrorsByAccessCodeAndIp( UserLog userLog, int nIntervalMinutes )
    {
        return _dao.selectLoginErrorsByAccessCodeAndIp( userLog, nIntervalMinutes );
    }

    /**
     * Removes a log line
     *
     * @param userLog
     *            the log line: access code, address, date and status
     */
    public static void removeUserLog( UserLog userLog )
    {
        _dao.deleteLog( userLog );
    }

    /**
     * Changes the status of a log line
     *
     * @param userLog
     *            the log line: access code, address, date and current status
     * @param nNewStatus
     *            the new status
     */
    public static void updateUserLogStatus( UserLog userLog, int nNewStatus )
    {
        _dao.updateLogStatus( userLog, nNewStatus );
    }
}

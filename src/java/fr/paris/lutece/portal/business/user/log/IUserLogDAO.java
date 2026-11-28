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

/**
 *
 * @author lenaini
 */
public interface IUserLogDAO
{
    /**
     * Insert a new record in the table of connections
     * 
     * @param userLog
     *            the UserLog Object
     */
    void insertLog( UserLog userLog );

    /**
     * Calculate the number of connections with a given ip_address by a determinate time
     * 
     * @param userLog
     *            The Log of connection
     * @param nIntervalMinutes
     *            The number of minutes since the last connection
     * @return int
     */
    int selectLoginErrors( UserLog userLog, int nIntervalMinutes );

    /**
     * Calculate the number of failed connections with a given access code during the last minutes, whatever the ip address
     * 
     * @param userLog
     *            The Log of connection, holding the access code
     * @param nIntervalMinutes
     *            The number of minutes since the last connection
     * @return the number of failed connections
     */
    int selectLoginErrorsByAccessCode( UserLog userLog, int nIntervalMinutes );

    /**
     * Counts the failures of an access code from an address during the last minutes
     *
     * @param userLog
     *            the access code and the address
     * @param nIntervalMinutes
     *            the interval
     * @return the number of failures
     */
    int selectLoginErrorsByAccessCodeAndIp( UserLog userLog, int nIntervalMinutes );

    /**
     * Deletes a log line (an attempt recorded before the check of the password, which finally succeeded or was refused by the lock)
     *
     * @param userLog
     *            the log line: access code, address, date and status
     */
    void deleteLog( UserLog userLog );

    /**
     * Changes the status of a log line
     *
     * @param userLog
     *            the log line: access code, address, date and current status
     * @param nNewStatus
     *            the new status
     */
    void updateLogStatus( UserLog userLog, int nNewStatus );
}

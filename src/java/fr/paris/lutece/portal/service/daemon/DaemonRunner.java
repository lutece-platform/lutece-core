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
package fr.paris.lutece.portal.service.daemon;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;

/**
 * Runs a daemon and tells what the run did, on the logger lutece.daemon.&lt;id of the daemon&gt; : one line at the INFO level when the run has counted something
 * (see {@link Daemon#countHandled}), at the DEBUG level otherwise. Called by every scheduler of daemons, the one of the core and the others.
 */
public final class DaemonRunner
{
    /** The logger of a daemon is this prefix followed by the id of the daemon */
    public static final String LOGGER_PREFIX = "lutece.daemon.";
    private static final RepeatedErrorLog FAILURES = new RepeatedErrorLog( LogManager.getLogger( ) );

    private static final String MESSAGE_FAILURE = "Could not process Daemon: ";

    private DaemonRunner( )
    {
    }

    /**
     * Gives the text to show as the logs of a run that failed, in place of the ones of the last successful run: the classes of the error, without its
     * messages, and what to search in the logs. For the schedulers of daemons, whose run is given the exception by {@link #run(String, Daemon)}.
     *
     * @param strId
     *            the id of the daemon
     * @param t
     *            the failure
     * @return the text
     * @since 8.1.1
     */
    public static String getFailureLogs( String strId, Throwable t )
    {
        return getFailureLogs( t, MESSAGE_FAILURE + strId );
    }

    static String getFailureLogs( Throwable t, String strSearch )
    {
        return "The run failed (" + RepeatedErrorLog.describe( t ) + "). Search the logs for: " + strSearch;
    }

    /**
     * Runs the daemon. A failure is logged here, a repeated one from time to time only, then given to the caller, which does not log it again.
     *
     * @param strId
     *            the id of the daemon
     * @param daemon
     *            the daemon
     */
    public static void run( String strId, Daemon daemon )
    {
        Logger logger = LogManager.getLogger( LOGGER_PREFIX + strId );
        logger.debug( "Daemon {} - starts processing.", strId );
        long lStart = System.nanoTime( );

        try
        {
            daemon.run( );
        }
        catch( Throwable t )
        {
            String strSummary = daemon.takeRunSummary( );
            FAILURES.error( strId, MESSAGE_FAILURE + strId + ( strSummary.isEmpty( ) ? "" : " (before the failure : " + strSummary + ")" ), t );
            throw t;
        }

        long lDuration = ( System.nanoTime( ) - lStart ) / 1_000_000;
        String strSummary = daemon.takeRunSummary( );

        if ( strSummary.isEmpty( ) )
        {
            logger.debug( "Daemon {} : end of process, nothing reported, {} ms", strId, lDuration );
        }
        else
        {
            logger.info( "Daemon {} : {}, {} ms", strId, strSummary, lDuration );
        }

        long nFailures = FAILURES.end( strId );

        if ( nFailures > 0 )
        {
            logger.info( "Daemon {} works again after {} failed run(s) in a row on this instance", strId, nFailures );
        }
    }
}

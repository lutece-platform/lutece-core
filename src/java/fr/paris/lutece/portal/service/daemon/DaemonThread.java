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
package fr.paris.lutece.portal.service.daemon;

import fr.paris.lutece.portal.service.plugin.PluginService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import jakarta.enterprise.context.Dependent;

import java.util.Date;

/**
 * This class performs methods to manage threads of execution for a given daemon instance
 */
@Dependent
public class DaemonThread implements Runnable
{
    private static final Logger LOGGER = LogManager.getLogger( );

    private DaemonEntry _entry;
    private String _strDaemonName;

    /**
     * Sets the daemon entry
     * 
     * @param entry
     *            The entry
     */
    public void setDaemonEntry( DaemonEntry entry )
    {
        _entry = entry;
    }

    /**
     * Get the daemon name
     * 
     * @return the daemon name
     */
    public String getDaemonName( )
    {
        return _strDaemonName;
    }

    /**
     * Execution process of the daemon associated with the thread This methods is called for regular interval
     */
    @Override
    public void run( )
    {
        if ( _entry.isRunning( ) )
        {
            if ( _strDaemonName == null )
            {
                _strDaemonName = "Daemon " + _entry.getId( );
            }

            Thread currentThread = Thread.currentThread( );
            String strPooledThreadName = currentThread.getName( );
            currentThread.setName( "Lutece-Daemon-" + _entry.getId( ) );

            Daemon daemon = _entry.getDaemon( );
            boolean bRunning = false;

            try
            {
                _entry.setLastRunDate( new Date( ) );
                _entry.setLastRunEndDate( null );
                
                if ( PluginService.isPluginEnable( daemon.getPluginName( ) ) )
                {
                    _entry.setInProgress( true );

                    try
                    {
                        bRunning = true;
                        DaemonRunner.run( _entry.getId( ), daemon );
                        bRunning = false;
                        _entry.setLastRunLogs( daemon.getLastRunLogs( ) );
                    }
                    finally
                    {
                        // a daemon that fails must not stay "in progress" until the next restart
                        _entry.setInProgress( false );
                    }
                }
                else
                {
                    _entry.setLastRunLogs( "Plugin not enabled" );
                    LogManager.getLogger( DaemonRunner.LOGGER_PREFIX + _entry.getId( ) ).debug( "Daemon {} not run: the plugin {} is not enabled", _entry.getId( ), daemon.getPluginName( ) );
                }
                
                _entry.setLastRunEndDate( new Date( ) );
            }
            catch( Throwable t )
            {
                // the screen of the daemons shows this failure, not the logs of the last successful run
                _entry.setLastRunEndDate( new Date( ) );

                // a failure of the daemon itself is already logged by DaemonRunner
                if ( bRunning )
                {
                    _entry.setLastRunLogs( DaemonRunner.getFailureLogs( _entry.getId( ), t ) );
                }
                else
                {
                    String strFailure = "The run of the daemon " + _entry.getId( ) + " failed outside of the daemon itself";
                    LOGGER.error( "{} (state of its plugin, or record of the run)", strFailure, t );
                    _entry.setLastRunLogs( DaemonRunner.getFailureLogs( t, strFailure ) );
                }
            }

            currentThread.setName( strPooledThreadName );
        }
        else
        {
            // A run already planned when the daemon was stopped: a normal race, not an error
            LogManager.getLogger( DaemonRunner.LOGGER_PREFIX + _entry.getId( ) ).debug( "Daemon's {} run not processed because it has been stopped. Will unschedule.", _entry.getId( ) );
            AppDaemonService.cancelScheduledThread( _entry.getId( ) );
        }
    }
}

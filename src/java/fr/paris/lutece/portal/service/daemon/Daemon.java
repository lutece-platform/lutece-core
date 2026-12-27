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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Interfaces for Daemons Service.
 */
public abstract class Daemon implements Runnable
{
    // //////////////////////////////////////////////////////////////////////////////
    // Constants
    public static final int STATUS_STOPPED = 0;
    public static final int STATUS_RUNNING = 1;

    /** The result for this daemon is not yet known. */
    public static final int RESULT_UNKNOWN = 0;

    /** A daemon has processed and it was successful */
    public static final int RESULT_SUCCESS = 1;

    /** A daemon has processed but it has failed */
    public static final int RESULT_FAILED = 2;

    /** A daemon is processing so its result is not yet known */
    public static final int RESULT_PROCESSING = 3;
    private StringBuilder _sbLastRunLogs;
    private int _nResult;
    private String _strPluginName;
    private final Map<String, Integer> _mapHandled = new LinkedHashMap<>( );
    private int _nFailed;
    private static final int MAX_LABELS = 20;
    private static final String OTHER_LABEL = "other";

    /**
     * Gets the plugin name
     *
     * @return the plugin name
     */
    public String getPluginName( )
    {
        return _strPluginName;
    }

    /**
     * Sets the plugin name
     *
     * @param pluginName
     *            The plugin name
     */
    public void setPluginName( String pluginName )
    {
        _strPluginName = pluginName;
    }

    /**
     * Returns the LastRunLogs
     *
     * @return The LastRunLogs
     */
    public String getLastRunLogs( )
    {
        return ( _sbLastRunLogs != null ?_sbLastRunLogs.toString( ) : "" );
    }

    /**
     * Sets the LastRunLogs
     *
     * @param strLastRunLogs
     *            The LastRunLogs
     */
    public void setLastRunLogs( String strLastRunLogs )
    {
        _sbLastRunLogs = new StringBuilder( strLastRunLogs ) ;
    }

    /**
     * Append to LastRunLogs
     *
     * @param strLastRunLogsPart
     *            The LastRunLogs part
     */
    public void appendLastRunLogs( String strLastRunLogsPart )
    {
    	if ( _sbLastRunLogs == null )
    	{
    		_sbLastRunLogs = new StringBuilder( strLastRunLogsPart ) ;
    	}
    	else
    	{
    		_sbLastRunLogs.append( strLastRunLogsPart ) ;
    	}
        
    }

    /**
     * Returns the Result
     *
     * @return The Result
     */
    public int getResult( )
    {
        return _nResult;
    }

    /**
     * Sets the Result
     *
     * @param nResult
     *            The Result
     */
    public void setResult( int nResult )
    {
        _nResult = nResult;
    }

    /**
     * Counts the items handled by the current run. A run that has counted something is summed up by one line at the INFO level on the logger
     * lutece.daemon.&lt;id of the daemon&gt;, the other runs by one line at the DEBUG level.
     *
     * @param strLabel
     *            What was done, a constant : "mail(s) sent"
     * @param nCount
     *            The number of items, nothing is counted if it is 0
     */
    protected void countHandled( String strLabel, int nCount )
    {
        synchronized( _mapHandled )
        {
            if ( nCount > 0 )
            {
                String strKey = _mapHandled.containsKey( strLabel ) || _mapHandled.size( ) < MAX_LABELS ? strLabel : OTHER_LABEL;
                _mapHandled.merge( strKey, nCount, Integer::sum );
            }
        }
    }

    /**
     * Counts an item that the current run could not handle. The error itself is logged by the daemon.
     */
    protected void countFailed( )
    {
        synchronized( _mapHandled )
        {
            _nFailed++;
        }
    }

    /**
     * Gives what the run has counted, and starts again from zero
     *
     * @return the summary, empty if nothing was counted
     */
    String takeRunSummary( )
    {
        synchronized( _mapHandled )
        {
            StringJoiner summary = new StringJoiner( ", " );
            _mapHandled.forEach( ( strLabel, nCount ) -> summary.add( nCount + " " + strLabel ) );

            if ( _nFailed > 0 )
            {
                summary.add( _nFailed + " error(s)" );
            }

            _mapHandled.clear( );
            _nFailed = 0;
            return summary.toString( );
        }
    }

    /**
     * Stop the daemon. Clean up allocated resources
     */
    protected void stop( )
    {
        // nothing by default
    }
}

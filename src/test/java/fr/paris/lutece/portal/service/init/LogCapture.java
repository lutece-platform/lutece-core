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
package fr.paris.lutece.portal.service.init;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.config.Property;

/**
 * Captures the events of one logger during a test
 */
public final class LogCapture implements AutoCloseable
{
    private final String _strLogger;
    private final String _strAppender;
    private final List<LogEvent> _listEvents = new CopyOnWriteArrayList<>( );
    private final AbstractAppender _appender;
    private final LoggerContext _context;
    private final LoggerConfig _loggerConfig;

    /**
     * Starts the capture
     *
     * @param strLogger
     *            the name of the logger (a dedicated name: its configuration is the one of its parent)
     */
    public LogCapture( String strLogger )
    {
        _strLogger = strLogger;
        _strAppender = "logCapture-" + strLogger;
        _appender = new AbstractAppender( _strAppender, null, null, true, Property.EMPTY_ARRAY )
        {
            @Override
            public void append( LogEvent event )
            {
                if ( _strLogger.equals( event.getLoggerName( ) ) )
                {
                    _listEvents.add( event.toImmutable( ) );
                }
            }
        };
        _appender.start( );
        _context = (LoggerContext) LogManager.getContext( false );
        _loggerConfig = _context.getConfiguration( ).getLoggerConfig( strLogger );
        _loggerConfig.addAppender( _appender, Level.ALL, null );
        _context.updateLoggers( );
    }

    /**
     * @return the logger
     */
    public Logger logger( )
    {
        return LogManager.getLogger( _strLogger );
    }

    /**
     * @param level
     *            a level
     * @return the messages of this level
     */
    public List<String> messages( Level level )
    {
        return _listEvents.stream( ).filter( e -> e.getLevel( ) == level ).map( e -> e.getMessage( ).getFormattedMessage( ) ).collect( Collectors.toList( ) );
    }

    /**
     * @return the number of events at WARN level or more severe
     */
    public long countWarnOrMore( )
    {
        return _listEvents.stream( ).filter( e -> e.getLevel( ).isMoreSpecificThan( Level.WARN ) ).count( );
    }

    @Override
    public void close( )
    {
        _loggerConfig.removeAppender( _strAppender );
        _context.updateLoggers( );
        _appender.stop( );
    }
}

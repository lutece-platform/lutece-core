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
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNERS OR CONTRIBUTORS BE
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
package fr.paris.lutece.portal.util.mvc.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.util.mvc.commons.annotations.View;

/**
 * A controller without a default view is written once as a warning, whatever the number of requests that show it
 */
public class MVCUtilsDefaultViewTest
{
    @Test
    public void testControllerWithoutDefaultViewIsWrittenOnce( )
    {
        List<LogEvent> listEvents = new CopyOnWriteArrayList<>( );
        AbstractAppender appender = new AbstractAppender( "MVCUtilsDefaultViewTest", null, null, true, Property.EMPTY_ARRAY )
        {
            @Override
            public void append( LogEvent event )
            {
                if ( event.getLevel( ).isMoreSpecificThan( Level.WARN ) )
                {
                    listEvents.add( event.toImmutable( ) );
                }
            }
        };
        Logger logger = (Logger) LogManager.getLogger( "lutece.mvc" );
        appender.start( );
        logger.addAppender( appender );

        try
        {
            for ( int i = 0; i < 5; i++ )
            {
                assertNull( MVCUtils.findDefaultViewMethod( NoDefaultView.class.getDeclaredMethods( ) ) );
            }
        }
        finally
        {
            logger.removeAppender( appender );
            appender.stop( );
        }

        assertEquals( 1, listEvents.size( ) );
        assertEquals( Level.WARN, listEvents.get( 0 ).getLevel( ) );
        assertTrue( listEvents.get( 0 ).getMessage( ).getFormattedMessage( ).contains( NoDefaultView.class.getName( ) ) );
        assertNull( listEvents.get( 0 ).getThrown( ) );
    }

    private static final class NoDefaultView
    {
        @View( "other" )
        public String getOther( )
        {
            return null;
        }
    }
}

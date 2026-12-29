/*
 * Copyright (c) 2002-2024, Mairie de Paris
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
package fr.paris.lutece.portal.web.upload;

import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.util.AppPropertiesService;

import java.io.IOException;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import fr.paris.lutece.util.http.SecurityUtil;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;

/**
 * A rewrite of the multipart filter from the com.oreilly.servlet package. The rewrite allows us to use initialization parameters specified in the Lutece
 * configuration files.
 */
public class DosGuardFilter implements Filter
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final Logger SECURITY_LOGGER = LogManager.getLogger( "lutece.security" );
    private static final long REFUSAL_LOG_INTERVAL_NANOS = java.time.Duration.ofMinutes( 1 ).toNanos( );
    private static final String ATTRIBUTE_CHECKED = "lutece.dosGuardFilter.checked";

    // properties
    private static String PROPERTY_DOSGUARDFILTER_MINCONTENTLENGTH = "lutece.upload.dosguard.minContentLength";
    private static String PROPERTY_DOSGUARDFILTER_MININTERVAL    = "lutece.upload.dosguard.minInterval";

    // constants
    private static int CONSTANT_DEFAULT_DOSGUARDFILTER_MINCONTENTLENGTH = 10240 ;
    private static int CONSTANT_DEFAULT_DOSGUARDFILTER_MININTERVAL = 2000 ;

    private static final String HEADER_TRANSFER_ENCODING = "Transfer-Encoding";
    private static final int SC_TOO_MANY_REQUESTS = 429;

    // Initial capacity of the HashMap
    private static final int INITIAL_CAPACITY = 100;
    private FilterConfig _filterConfig;

    // The size under which requests are allowed systematically
    private int _nMinContentLength;

    // The minimum interval allowed between two requests from the same client
    private int _nMinInterval;

    // The HashMap used to store IP/time entries
    private Map<String, Long> _mapLastRequestTimes;

    // The LinkedList used to store entries in their order of arrival (to speed
    // up cleaning the HashMap)
    private LinkedList<Entry> _listOrderedRequests;

    // The refusals not written yet, and the time of the last message
    private int _nRefused;
    private Long _lastRefusalLog;

    /**
     * {@inheritDoc}
     */
    @Override
    public void init( FilterConfig config ) throws ServletException
    {
        _filterConfig = config;
        _mapLastRequestTimes = new HashMap<String, Long>( INITIAL_CAPACITY );
        _listOrderedRequests = new LinkedList<Entry>( );

        _nMinContentLength = AppPropertiesService.getPropertyInt( PROPERTY_DOSGUARDFILTER_MINCONTENTLENGTH, CONSTANT_DEFAULT_DOSGUARDFILTER_MINCONTENTLENGTH ) ;
        _nMinInterval = AppPropertiesService.getPropertyInt( PROPERTY_DOSGUARDFILTER_MININTERVAL, CONSTANT_DEFAULT_DOSGUARDFILTER_MININTERVAL ) ;

    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void destroy( )
    {
        // Do nothing
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void doFilter( ServletRequest request, ServletResponse response, FilterChain chain ) throws IOException, ServletException
    {
        // mapped on REQUEST and FORWARD (the root URL forwards to Portal.jsp): a request is checked and counted once
        if ( request.getAttribute( ATTRIBUTE_CHECKED ) != null )
        {
            chain.doFilter( request, response );
            return;
        }

        request.setAttribute( ATTRIBUTE_CHECKED, Boolean.TRUE );

        // DOS check: the client address is the real one (X-Forwarded-For only from a declared proxy, lutece.security.trustedProxies),
        // so that the clients behind a front end are told apart; a body without length (chunked transfer) counts as a large one
        String strRemoteAddr = ( request instanceof HttpServletRequest ) ? SecurityUtil.getRealIp( (HttpServletRequest) request ) : request.getRemoteAddr( );
        long lContentLength = request.getContentLengthLong( );
        boolean bBodyWithoutLength = ( lContentLength < 0 ) && ( request instanceof HttpServletRequest )
                && ( ( (HttpServletRequest) request ).getHeader( HEADER_TRANSFER_ENCODING ) != null );

        if ( this.isAllowed( strRemoteAddr, bBodyWithoutLength ? Long.MAX_VALUE : lContentLength ) )
        {
            chain.doFilter( request, response );
        }
        else
            if ( response instanceof HttpServletResponse )
            {
                logRefusal( request );
                ( (HttpServletResponse) response ).sendError( SC_TOO_MANY_REQUESTS );
            }
            else
            {
                throw new ServletException( "DOS Guard : Too many upload from the same IP !" );
            }
    }

    /**
     * Writes the refusals, at most one per minute: a flood of requests is what this filter refuses, it must not fill the logs. The number of refusals that were
     * not written is given with the next one.
     *
     * @param request
     *            the refused request
     */
    private synchronized void logRefusal( ServletRequest request )
    {
        _nRefused++;
        long lNow = System.nanoTime( );

        if ( ( _lastRefusalLog == null ) || ( lNow - _lastRefusalLog >= REFUSAL_LOG_INTERVAL_NANOS ) )
        {
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LIMIT_REACHED, SecurityRefusalLog.REASON_TOO_MANY_REQUESTS, null,
                    ( request instanceof HttpServletRequest httpRequest ) ? httpRequest : null, "DosGuard" );

            if ( _nRefused > 1 )
            {
                SECURITY_LOGGER.warn( "DOS Guard: {} other large request(s) refused since the last message", _nRefused - 1 );
            }

            _nRefused = 0;
            _lastRefusalLog = lNow;
        }
    }

    /**
     * Checks if a client is allowed to make a request of the given size at the present time.
     *
     * @param strRemoteAddr
     *            the address of the client
     * @param iContentLength
     *            the size of the request
     * @return true if the request is allowed
     */
    public boolean isAllowed( String strRemoteAddr, int iContentLength )
    {
        return isAllowed( strRemoteAddr, (long) iContentLength );
    }

    /**
     * Checks if a client is allowed to make a request at the present time.
     *
     * @param strRemoteAddr
     *            the IP address of the client
     * @param iContentLength
     *            the size of the request
     * @return true if allowed, false otherwize
     */
    private synchronized boolean isAllowed( String strRemoteAddr, long iContentLength )
    {
        LOGGER.debug( "DosGuard : isAllowed({}, {})", strRemoteAddr, iContentLength );

        // Ignore requests if minInterval is negative (e.g. -1)
        if ( _nMinInterval < 0 )
        {
            LOGGER.debug( "minInterval is below minimum, ignored" );

            return true;
        }

        // Ignore the requests under the minimum size
        if ( iContentLength < _nMinContentLength )
        {
            LOGGER.debug( "ContentLength is below minimum, ignored" );

            return true;
        }

        // Record the time of this request
        long lRequestTime = System.currentTimeMillis( );
        LOGGER.debug( "Request time : {}", lRequestTime );

        // Test if IP was previously recorded
        Long previousRequestTime = _mapLastRequestTimes.get( strRemoteAddr );
        LOGGER.debug( "Previous request time : {}", previousRequestTime );

        if ( previousRequestTime != null )
        {
            LOGGER.debug( "IP is in the map" );

            // Test if IP is allowed to make a new request
            if ( lRequestTime > ( previousRequestTime.longValue( ) + _nMinInterval ) )
            {
                LOGGER.debug( "IP is allowed to make a new request" );

                // Clean up
                this.cleanExpiredEntries( );

                // Update the map with the new time
                _mapLastRequestTimes.put( strRemoteAddr, Long.valueOf( lRequestTime ) );

                // Add a new entry in the list
                _listOrderedRequests.addFirst( new Entry( strRemoteAddr, lRequestTime ) );

                return true;
            }

            LOGGER.debug( "IP is not allowed to make a new request" );

            return false;
        }

        LOGGER.debug( "IP is not in the map" );

        // Clean up
        this.cleanExpiredEntries( );

        // Add the IP and the time to the map
        _mapLastRequestTimes.put( strRemoteAddr, Long.valueOf( lRequestTime ) );

        // Add a new entry in the list
        _listOrderedRequests.addFirst( new Entry( strRemoteAddr, lRequestTime ) );

        return true;
    }

    /**
     * Cleans the internal map from expired entries.
     */
    private void cleanExpiredEntries( )
    {
        LOGGER.debug( "DosGuard.class : cleanExpiredEntries()" );

        if ( CollectionUtils.isNotEmpty( _listOrderedRequests ) )
        {
            // Expired entries are those where the IP can't be blocked anymore
            long lMinTime = System.currentTimeMillis( ) - _nMinInterval;

            LOGGER.debug( "Min time : {}", lMinTime );

            // Read entries from the list, remove them as long as they are expired
            boolean bDone = false;

            while ( !bDone && CollectionUtils.isNotEmpty( _listOrderedRequests ) )
            {
                // The list is ordered by arrival time, so the last one is the
                // oldest
                Entry lastEntry = _listOrderedRequests.getLast( );

                if ( lastEntry.getRequestTime( ) < lMinTime )
                {
                    // The entry is expired, remove it from the map and the list
                    _mapLastRequestTimes.remove( lastEntry.getRemoteAddr( ) );
                    _listOrderedRequests.removeLast( );

                    LOGGER.debug( "Removing [{}, {}]", lastEntry.getRemoteAddr( ), lastEntry.getRequestTime( ) );
                }
                else
                {
                    bDone = true;
                }
            }
        }
    }

    /**
     * Utility class used to store entries in the list.
     */
    private static class Entry
    {
        private String _strRemoteAddr;
        private long _lRequestTime;

        /**
         * Constructor
         * 
         * @param strRemoteAddr
         *            The remote address
         * @param lRequestTime
         *            The request time
         */
        public Entry( String strRemoteAddr, long lRequestTime )
        {
            this._strRemoteAddr = strRemoteAddr;
            this._lRequestTime = lRequestTime;
        }

        /**
         * Gets the remote address
         * 
         * @return The remote address
         */
        public String getRemoteAddr( )
        {
            return _strRemoteAddr;
        }

        /**
         * Gets the request time
         * 
         * @return The request time
         */
        public long getRequestTime( )
        {
            return _lRequestTime;
        }
    }
}

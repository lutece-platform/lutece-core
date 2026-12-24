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
package fr.paris.lutece.portal.service.database;

import fr.paris.lutece.util.pool.PoolManager;
import fr.paris.lutece.util.pool.service.ConnectionService;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Class for Plugins connection services.
 */
public class PluginConnectionService
{
    private String _strPoolName;

    /**
     * Creates a new PluginConnectionService object.
     *
     * @param strPoolName
     *            Rhe name of the pool
     */
    public PluginConnectionService( String strPoolName )
    {
        setPool( strPoolName );
    }

    /**
     * Sets the pool to be used by this Connection Service
     *
     * @param strPoolName
     *            The name of the pool
     */
    public final void setPool( String strPoolName )
    {
        _strPoolName = strPoolName;
    }

    /**
     * Returns a connection to database from the pool name
     *
     * @return a connection to database from the pool
     */
    public Connection getConnection( )
    {
        PoolManager poolManager = AppConnectionService.getPoolManager( );
        return poolManager.getConnection( _strPoolName );
    }

    /**
     * Returns a connection to database from the pool name, the failure of the pool being thrown rather than logged and turned into a null
     * connection. The connection is given back with {@link #freeConnection(Connection)}.
     *
     * @return a connection to database from the pool, never null
     * @throws SQLException
     *             the error of the pool when no connection could be obtained (for example a timeout of a pool exhausted), or if the pool is
     *             not defined
     */
    public Connection getConnectionOrThrow( ) throws SQLException
    {
        PoolManager poolManager = AppConnectionService.getPoolManager( );
        ConnectionService pool = poolManager.getConnectionService( _strPoolName );
        if ( pool == null )
        {
            throw new SQLException( "The pool " + _strPoolName + " is not defined" );
        }
        return pool.getConnectionOrThrow( );
    }

    /**
     * Releases a connection and replaces it in the pool
     *
     * @param conn
     *            The connection to realease
     */
    public void freeConnection( Connection conn )
    {
        PoolManager poolManager = AppConnectionService.getPoolManager( );
        poolManager.freeConnection( _strPoolName, conn );
    }

    /**
     * Gets the pool name
     * 
     * @return the pool name
     */
    public String getPoolName( )
    {
        return _strPoolName;
    }

    /**
     * Gets the pool provider name
     * 
     * @return the pool provider name
     */
    public String getPoolProvider( )
    {
        PoolManager poolManager = AppConnectionService.getPoolManager( );
        return poolManager.getPoolProvider( _strPoolName );
    }

}

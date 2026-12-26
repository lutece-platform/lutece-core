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
package fr.paris.lutece.util.sql;

import java.security.SecureRandom;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.database.AppConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginDefaultImplementation;
import fr.paris.lutece.test.LuteceTestCase;

public class DAOUtilTest extends LuteceTestCase
{
    // Any table would be ok here
    private static final String SQL_INSERT = " INSERT INTO core_datastore ( entity_key, entity_value ) VALUES ( ? , ? ) ";
    private static final String SQL_DELETE = " DELETE FROM core_datastore where entity_key = ? ";
    private static final String TESTKEY = "daoutiltestkey";
    private static final String TESTVALUE = "daoutiltestvalue";
    private static final String SQL_INSERT_ADMIN_USER = " INSERT INTO core_admin_user ( access_code, last_name, first_name, email ) VALUES ( ?, 'x', 'x', 'x' ) ";
    private static final String SQL_SELECT_ADMIN_USER = " SELECT access_code FROM core_admin_user WHERE id_user = ? ";
    private static final String SQL_DELETE_ADMIN_USER = " DELETE FROM core_admin_user WHERE access_code = ? ";

    @Test
    public void testDAOUtil_str( )
    {
    	try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT ) )
    	{
    		doTest( daoUtil, false );
    	}       
        catch( Exception e )
        {
            fail( );
        }
    }
    @Test
    public void testDAOUtil_str_int( )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT, Statement.RETURN_GENERATED_KEYS ) )
        {
        	doTest( daoUtil, true );
        }
        catch( Exception e )
        {
            fail( );
        }
    }
    @Test
    public void testDAOUtil_str_plugin( )
    {
        Plugin p = new PluginDefaultImplementation( );
        p.setName( "core" ); // DAOUtil.DEFAULT_MODULE_NAME
        p.setConnectionService( AppConnectionService.getDefaultConnectionService( ) );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT, p ) )
        {
        	doTest( daoUtil, false );
        }
        catch( Exception e )
        {
            fail( );
        }
    }
    @Test
    public void testDAOUtil_str_int_plugin( )
    {
        Plugin p = new PluginDefaultImplementation( );
        p.setName( "core" ); // DAOUtil.DEFAULT_MODULE_NAME
        p.setConnectionService( AppConnectionService.getDefaultConnectionService( ) );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT, Statement.RETURN_GENERATED_KEYS, p ) )
        {
        	doTest( daoUtil, true );
        }
        catch( Exception e )
        {
            fail( );
        }
    }

    private void doTest( DAOUtil daoUtil, boolean hasGeneratedKey )
    {
        String key = TESTKEY + new SecureRandom( ).nextLong( );
        try
        {
            daoUtil.setString( 1, key );
            daoUtil.setString( 2, TESTVALUE );
            daoUtil.executeUpdate( );
            if ( hasGeneratedKey )
            {
                // For now let's just test that there is no generated key
                // we don't have a table in the core that is created
                // with a generated key correctly in the different databases
                // With mysql and hsql, the result set is empty.
                // With postgresql, the result set has all the inserted values.
                assertNotNull( "There should be a generatedkey resultset", daoUtil.getGeneratedKeysResultSet( ) );
            }
        }
        finally
        {
            daoUtil.free( );
        }

        try ( DAOUtil daoUtildelete = new DAOUtil( SQL_DELETE ) )
        {
            daoUtildelete.setString( 1, key );
            daoUtildelete.executeUpdate( );
        }
        catch( Exception e )
        {
            fail( );
        }
    }
    @Test
    public void testDAOUtil_str_FAIL_NO_GENERATED_KEYS( )
    {
        String key = TESTKEY + new SecureRandom( ).nextLong( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT, Statement.NO_GENERATED_KEYS ) )
        {
            daoUtil.setString( 1, key );
            daoUtil.setString( 2, TESTVALUE );
            daoUtil.executeUpdate( );
        }
        catch( Exception e )
        {
            fail( );
        }

        try ( DAOUtil daoUtildelete = new DAOUtil( SQL_DELETE ) )
        {
            daoUtildelete.setString( 1, key );
            daoUtildelete.executeUpdate( );
        }
        catch( Exception e )
        {
            fail( );
        }
    }

    /**
     * executeUpdateUnlessConstraintViolation reads the generated keys as executeUpdate does (identity column id_user of core_admin_user), and
     * returns false on a duplicate (unique constraint on the access code), with no generated key to read
     */
    @Test
    public void testExecuteUpdateUnlessConstraintViolationReadsTheGeneratedKeys( )
    {
        String strAccessCode = TESTKEY + new SecureRandom( ).nextLong( );
        int nUserId = -1;

        try
        {
            try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT_ADMIN_USER, Statement.RETURN_GENERATED_KEYS ) )
            {
                daoUtil.setString( 1, strAccessCode );
                assertTrue( daoUtil.executeUpdateUnlessConstraintViolation( ) );
                assertTrue( daoUtil.nextGeneratedKey( ), "a generated key" );
                nUserId = daoUtil.getGeneratedKeyInt( 1 );
            }

            try ( DAOUtil daoUtil = new DAOUtil( SQL_SELECT_ADMIN_USER ) )
            {
                daoUtil.setInt( 1, nUserId );
                daoUtil.executeQuery( );
                assertTrue( daoUtil.next( ), "the generated key is the identifier of the inserted line" );
                assertEquals( strAccessCode, daoUtil.getString( 1 ) );
            }

            try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT_ADMIN_USER, Statement.RETURN_GENERATED_KEYS ) )
            {
                daoUtil.setString( 1, strAccessCode );
                assertFalse( daoUtil.executeUpdateUnlessConstraintViolation( ), "a duplicate is refused without error" );
            }
        }
        finally
        {
            try ( DAOUtil daoUtil = new DAOUtil( SQL_DELETE_ADMIN_USER ) )
            {
                daoUtil.setString( 1, strAccessCode );
                daoUtil.executeUpdate( );
            }
        }
    }

    /**
     * The debug log of the statements holds no text : it may be a password, a token or personal data
     */
    @Test
    public void testDebugLogHoldsNoText( )
    {
        List<String> listMessages = new java.util.concurrent.CopyOnWriteArrayList<>( );
        org.apache.logging.log4j.core.Logger logger = (org.apache.logging.log4j.core.Logger) org.apache.logging.log4j.LogManager.getLogger( "lutece.debug.sql.lutece" );
        org.apache.logging.log4j.Level level = logger.getLevel( );
        org.apache.logging.log4j.core.appender.AbstractAppender appender = new org.apache.logging.log4j.core.appender.AbstractAppender( "logContent", null, null,
                true, org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY )
        {
            @Override
            public void append( org.apache.logging.log4j.core.LogEvent event )
            {
                listMessages.add( event.getMessage( ).getFormattedMessage( ) + " " + event.getThrown( ) );
            }
        };
        appender.start( );
        logger.addAppender( appender );
        logger.setLevel( org.apache.logging.log4j.Level.ALL );
        try
        {
            try ( DAOUtil daoUtil = new DAOUtil( " SELECT entity_key FROM core_datastore WHERE entity_key = ? AND entity_value = ? AND 12 = ? " ) )
            {
                daoUtil.setString( 1, "canary-key" );
                daoUtil.setObject( 2, "canary-value" );
                daoUtil.setInt( 3, 12 );
                daoUtil.executeQuery( );
            }
        }
        finally
        {
            logger.removeAppender( appender );
            logger.setLevel( level );
            appender.stop( );
        }
        String strLog = listMessages.toString( );
        assertTrue( strLog.contains( "FROM core_datastore" ), strLog );
        assertTrue( strLog.contains( "Index : '1'       Value : 'text (10 characters)'" ), strLog );
        assertTrue( strLog.contains( "Index : '3'       Value : '12'" ), strLog );
        assertFalse( strLog.contains( "canary" ), strLog );
    }
}

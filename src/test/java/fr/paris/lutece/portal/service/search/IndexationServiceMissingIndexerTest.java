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
package fr.paris.lutece.portal.service.search;

import org.apache.logging.log4j.Level;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.business.indexeraction.IndexerAction;
import fr.paris.lutece.portal.business.indexeraction.IndexerActionHome;
import fr.paris.lutece.portal.service.init.LogCapture;
import fr.paris.lutece.test.LuteceTestCase;

/**
 * The action of an indexer that is not registered waits in the queue, and the log names the indexer
 */
public class IndexationServiceMissingIndexerTest extends LuteceTestCase
{
    private static final String NAME = "MissingIndexer";

    @Test
    public void testMissingIndexerIsNamed( )
    {
        IndexationService.processIndexing( true );
        IndexationService.addIndexerAction( "1", NAME, IndexerAction.TASK_MODIFY );
        try ( LogCapture log = new LogCapture( IndexationService.class.getName( ) ) )
        {
            IndexationService.processIndexing( false );
            IndexationService.processIndexing( false );

            assertEquals( 1, log.messages( Level.WARN ).stream( ).filter( s -> s.contains( NAME ) ).count( ) );
            assertEquals( 0, log.messages( Level.ERROR ).stream( ).filter( s -> s.contains( NAME ) ).count( ) );
            assertTrue( IndexerActionHome.getList( ).stream( ).anyMatch( action -> NAME.equals( action.getIndexerName( ) ) ) );
        }
        finally
        {
            IndexerActionHome.getList( ).stream( ).filter( action -> NAME.equals( action.getIndexerName( ) ) )
                    .forEach( action -> IndexationService.removeIndexerAction( action.getIdAction( ) ) );
        }
    }
}

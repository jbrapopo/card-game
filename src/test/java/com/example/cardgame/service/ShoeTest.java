package com.example.cardgame.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.List;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShoeTest {
    private final Fakes fakes = new Fakes();

    @Test
    void shuffleRecordsTheNewVersionThenStoresAShuffleOfTheUndealtCards() {
        List<Long> undealt = LongStream.rangeClosed(1, 52).boxed().toList();
        when(fakes.cards.undealtIds(1)).thenReturn(undealt);

        fakes.shoe.shuffle(fakes.daos(), 1, 5);

        InOrder inOrder = inOrder(fakes.shoeOrder);
        inOrder.verify(fakes.shoeOrder).setVersion(1, 5);
        inOrder.verify(fakes.shoeOrder).replace(eq(1L), anyList());
        assertThat(replacedOrder()).containsExactlyInAnyOrderElementsOf(undealt).isNotEqualTo(undealt);
    }

    @Test
    void takeTrustsTheOrderWhenRedisHasThePreviousVersion() {
        when(fakes.shoeOrder.version(1)).thenReturn(4L);
        when(fakes.shoeOrder.take(1, 2)).thenReturn(List.of(3L, 1L));

        assertThat(fakes.shoe.take(fakes.daos(), 1, 2, 5)).containsExactly(3L, 1L);

        verify(fakes.cards, never()).undealtIds(anyLong());
        verify(fakes.shoeOrder, never()).replace(anyLong(), anyList());
        InOrder inOrder = inOrder(fakes.shoeOrder);
        inOrder.verify(fakes.shoeOrder).setVersion(1, 5);   // recorded before the order changes
        inOrder.verify(fakes.shoeOrder).take(1, 2);
    }

    @Test
    void takeRebuildsTheOrderWhenRedisMissedAChange() {
        // Redis holds version 4 from a transaction that rolled back; the database is still at version 3.
        when(fakes.shoeOrder.version(1)).thenReturn(4L);
        when(fakes.cards.undealtIds(1)).thenReturn(List.of(1L, 2L, 3L));

        fakes.shoe.take(fakes.daos(), 1, 2, 4);

        assertThat(replacedOrder()).containsExactlyInAnyOrder(1L, 2L, 3L);
        verify(fakes.shoeOrder).take(1, 2);
    }

    @Test
    void takeRebuildsTheOrderWhenRedisLostIt() {
        when(fakes.shoeOrder.version(1)).thenReturn(null);
        when(fakes.cards.undealtIds(1)).thenReturn(List.of(1L, 2L, 3L));

        fakes.shoe.take(fakes.daos(), 1, 2, 7);

        assertThat(replacedOrder()).containsExactlyInAnyOrder(1L, 2L, 3L);
    }

    @Test
    void addRebuildsAnOutOfDateOrderThenAppendsTheNewCardsLast() {
        // The cards table already lists the new cards as undealt; they must not be shuffled in.
        when(fakes.shoeOrder.version(1)).thenReturn(null);
        when(fakes.cards.undealtIds(1)).thenReturn(List.of(1L, 2L, 3L, 10L, 11L));

        fakes.shoe.add(fakes.daos(), 1, List.of(10L, 11L), 2);

        assertThat(replacedOrder()).containsExactlyInAnyOrder(1L, 2L, 3L);
        InOrder inOrder = inOrder(fakes.shoeOrder);
        inOrder.verify(fakes.shoeOrder).setVersion(1, 2);
        inOrder.verify(fakes.shoeOrder).append(1, List.of(10L, 11L));
    }

    private List<Long> replacedOrder() {
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Long>> order = ArgumentCaptor.forClass(List.class);
        verify(fakes.shoeOrder).replace(eq(1L), order.capture());
        return order.getValue();
    }
}

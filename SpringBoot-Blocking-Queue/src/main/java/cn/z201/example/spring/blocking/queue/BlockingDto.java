package cn.z201.example.spring.blocking.queue;

import lombok.Getter;
import lombok.Setter;
import lombok.EqualsAndHashCode;

/**
 * @author z201.coding@gmail.com
 **/

@Getter
@Setter
@EqualsAndHashCode
public class BlockingDto implements Comparable<BlockingDto> {

    private Long id;

    public BlockingDto(Long id) {
        this.id = id;
    }

    @Override
    public int compareTo(BlockingDto o) {
        if (this.id == null && o.id == null) return 0;
        if (this.id == null) return -1;
        if (o.id == null) return 1;
        return this.id.compareTo(o.id);
    }

}

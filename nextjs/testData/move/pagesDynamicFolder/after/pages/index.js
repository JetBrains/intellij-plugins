import Link from 'next/link'

export default function Home() {
  return (
    <ul>
      <li><Link href="/post/test/[id]">Post</Link></li>
      <li><Link href="/post/test/[id]/[comment]">Comment</Link></li>
      <li><Link href="/post/test/first/first-comment">First comment</Link></li>
    </ul>
  )
}
